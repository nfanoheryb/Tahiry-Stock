package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CounterBatchItem
import com.example.data.CounterMode
import com.example.data.InventoryRepository
import com.example.model.Expense
import com.example.model.ExpenseCategory
import com.example.model.MovementType
import com.example.model.PartCategory
import com.example.model.SparePart
import com.example.model.StockMovement
import com.example.model.StockStatus
import com.example.model.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StockFilter(val label: String) {
    ALL("Rehetra"),
    LOW_OR_OUT("Kely / Lany"),
    NEGATIVE("Latsaky ny 0"),
    MARGIN_ALERT("Vidiny olana"),
}

enum class SortOption(val label: String) {
    NAME_ASC("Anarana (A–Z)"),
    STOCK_ASC("Stock (Kely → Be)"),
    STOCK_DESC("Stock (Be → Kely)"),
    VALUE_DESC("Sandany (Be → Kely)"),
    REF_CODE("Laharana (n°)"),
}

data class InventoryOverviewStats(
    val totalSkus: Int,
    val totalUnits: Long,
    val totalCostValue: Long,
    val totalRetailValue: Long,
    val projectedProfit: Long,
    val negativeCount: Int,
    val outOfStockCount: Int,
    val lowStockCount: Int,
    val pricingAlertCount: Int,
    val categoryTotals: List<CategorySummary>,
)

data class CategorySummary(
    val category: String,
    val skuCount: Int,
    val totalCostValue: Long,
    val fractionOfTotal: Float,
)

class InventoryViewModel(
    private val repository: InventoryRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(StockFilter.ALL)
    val selectedFilter: StateFlow<StockFilter> = _selectedFilter.asStateFlow()

    private val _selectedCategory = MutableStateFlow<PartCategory?>(null)
    val selectedCategory: StateFlow<PartCategory?> = _selectedCategory.asStateFlow()

    private val _selectedExpenseCategory = MutableStateFlow<ExpenseCategory?>(null)
    val selectedExpenseCategory: StateFlow<ExpenseCategory?> = _selectedExpenseCategory.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.NAME_ASC)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _counterMode = MutableStateFlow(CounterMode.SALE)
    val counterMode: StateFlow<CounterMode> = _counterMode.asStateFlow()

    private val _counterCart = MutableStateFlow<Map<String, Long>>(emptyMap())
    val counterCart: StateFlow<Map<String, Long>> = _counterCart.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _pendingImportLink = MutableStateFlow<String?>(null)
    val pendingImportLink: StateFlow<String?> = _pendingImportLink.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val partsState: StateFlow<UiState<List<SparePart>>> = repository.observeParts()
        .map<List<SparePart>, UiState<List<SparePart>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing parts", error)
            emit(UiState.Error(error.message ?: "Tsy afaka naka ny lisitry ny kojakoja"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val movementsState: StateFlow<UiState<List<StockMovement>>> = repository.observeMovements()
        .map<List<StockMovement>, UiState<List<StockMovement>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing movements", error)
            emit(UiState.Error(error.message ?: "Tsy afaka naka ny tantaran'ny hetsika"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val expensesState: StateFlow<UiState<List<Expense>>> = repository.observeExpenses()
        .map<List<Expense>, UiState<List<Expense>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing expenses", error)
            emit(UiState.Error(error.message ?: "Tsy afaka naka ny lisitry ny fandaniana"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val filteredParts: StateFlow<List<SparePart>> = combine(
        partsState,
        _searchQuery,
        _selectedFilter,
        _selectedCategory,
        _sortOption,
    ) { state, query, filter, category, sort ->
        val items = (state as? UiState.Success)?.data ?: emptyList()
        val q = query.trim()
        val filtered = items.filter { part ->
            val matchesQuery = q.isEmpty() ||
                part.name.contains(q, ignoreCase = true) ||
                part.refCode.contains(q, ignoreCase = true) ||
                part.category.contains(q, ignoreCase = true)

            val matchesFilter = when (filter) {
                StockFilter.ALL -> true
                StockFilter.LOW_OR_OUT -> part.stockStatus == StockStatus.LOW_STOCK ||
                    part.stockStatus == StockStatus.OUT_OF_STOCK ||
                    part.stockStatus == StockStatus.NEGATIVE
                StockFilter.NEGATIVE -> part.quantity < 0L
                StockFilter.MARGIN_ALERT -> part.hasPricingAlert
            }

            val matchesCat = category == null || part.category == category.label
            matchesQuery && matchesFilter && matchesCat
        }

        when (sort) {
            SortOption.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            SortOption.STOCK_ASC -> filtered.sortedBy { it.quantity }
            SortOption.STOCK_DESC -> filtered.sortedByDescending { it.quantity }
            SortOption.VALUE_DESC -> filtered.sortedByDescending { it.totalCostValue }
            SortOption.REF_CODE -> filtered.sortedWith(
                compareBy<SparePart> { it.refCode.isBlank() }
                    .thenBy { it.refCode.toLongOrNull() ?: Long.MAX_VALUE }
                    .thenBy { it.refCode }
                    .thenBy { it.name.lowercase() }
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
    )

    val filteredExpenses: StateFlow<List<Expense>> = combine(
        expensesState,
        _selectedExpenseCategory,
    ) { state, category ->
        val items = (state as? UiState.Success)?.data ?: emptyList()
        if (category == null) items else items.filter { it.category == category.label }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
    )

    val totalExpenses: StateFlow<Long> = expensesState.map { state ->
        (state as? UiState.Success)?.data?.sumOf { it.amount } ?: 0L
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = 0L,
    )

    val overviewStats: StateFlow<InventoryOverviewStats?> = partsState.map { state ->
        val parts = (state as? UiState.Success)?.data ?: return@map null
        val totalCost = parts.sumOf { it.totalCostValue }
        val totalRetail = parts.sumOf { it.totalRetailValue }
        val totalUnits = parts.sumOf { maxOf(0L, it.quantity) }
        val negative = parts.count { it.quantity < 0L }
        val out = parts.count { it.quantity == 0L }
        val low = parts.count { it.stockStatus == StockStatus.LOW_STOCK }
        val pricingAlerts = parts.count { it.hasPricingAlert }

        val categories = parts.groupBy { it.category }.map { (cat, list) ->
            val catValue = list.sumOf { it.totalCostValue }
            CategorySummary(
                category = cat,
                skuCount = list.size,
                totalCostValue = catValue,
                fractionOfTotal = if (totalCost > 0L) (catValue.toFloat() / totalCost.toFloat()).coerceIn(0f, 1f) else 0f,
            )
        }.sortedByDescending { it.totalCostValue }

        InventoryOverviewStats(
            totalSkus = parts.size,
            totalUnits = totalUnits,
            totalCostValue = totalCost,
            totalRetailValue = totalRetail,
            projectedProfit = totalRetail - totalCost,
            negativeCount = negative,
            outOfStockCount = out,
            lowStockCount = low,
            pricingAlertCount = pricingAlerts,
            categoryTotals = categories,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
    )

    init {
        viewModelScope.launch {
            _isBusy.value = true
            repository.ensureInitialCatalogSeeded()
                .onSuccess { count ->
                    if (count > 0) {
                        _snackbarMessages.tryEmit("Nampidirina ho azy tao an-toerana ny kojakoja $count.")
                    }
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny fanombohana ny tahiry.")
                }
            _isBusy.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: StockFilter) {
        _selectedFilter.value = filter
    }

    fun selectCategory(category: PartCategory?) {
        _selectedCategory.value = category
    }

    fun selectExpenseCategory(category: ExpenseCategory?) {
        _selectedExpenseCategory.value = category
    }

    fun applyQuickFilter(filter: StockFilter, category: PartCategory? = null) {
        _selectedFilter.value = filter
        _selectedCategory.value = category
    }

    fun selectSortOption(option: SortOption) {
        _sortOption.value = option
    }

    fun setCounterMode(mode: CounterMode) {
        _counterMode.value = mode
    }

    fun onIncomingShareLink(link: String) {
        _pendingImportLink.value = link
    }

    fun dismissPendingImportLink() {
        _pendingImportLink.value = null
    }

    fun updateCartQuantity(partId: String, delta: Long) {
        _counterCart.update { current ->
            val existing = current[partId] ?: 0L
            val updated = (existing + delta).coerceAtLeast(0L)
            if (updated == 0L) current - partId else current + (partId to updated)
        }
    }

    fun clearCart() {
        _counterCart.value = emptyMap()
    }

    fun commitCounter(note: String) {
        val parts = (partsState.value as? UiState.Success)?.data ?: return
        val partsById = parts.associateBy { it.id }
        val entries = _counterCart.value.mapNotNull { (id, qty) ->
            val part = partsById[id]
            if (part != null && qty > 0L) CounterBatchItem(part, qty) else null
        }
        if (entries.isEmpty()) return

        val mode = _counterMode.value
        viewModelScope.launch {
            _isBusy.value = true
            repository.commitCounterBatch(entries, mode, note)
                .onSuccess { count ->
                    _counterCart.value = emptyMap()
                    val label = if (mode == CounterMode.SALE) "Varotra" else "Famerenana stock"
                    _snackbarMessages.tryEmit("$label voasoratra ho an'ny kojakoja $count.")
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny fanoratana ny hetsika.")
                }
            _isBusy.value = false
        }
    }

    fun quickAdjustStock(part: SparePart, delta: Long, type: MovementType, note: String = "") {
        viewModelScope.launch {
            repository.adjustSinglePartStock(part, delta, type, note)
                .onSuccess {
                    val action = if (delta < 0) "Lafo" else "Nampiana"
                    _snackbarMessages.tryEmit("$action ${kotlin.math.abs(delta)} × ${part.name}")
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny fanovana stock.")
                }
        }
    }

    fun savePart(
        existingPartId: String?,
        refCode: String,
        name: String,
        category: String,
        quantity: Long,
        purchasePrice: Long,
        sellingPrice: Long,
        lowStockThreshold: Long,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.upsertPart(
                existingPartId = existingPartId,
                refCode = refCode,
                name = name,
                category = category,
                quantity = quantity,
                purchasePrice = purchasePrice,
                sellingPrice = sellingPrice,
                lowStockThreshold = lowStockThreshold,
            ).onSuccess {
                _snackbarMessages.tryEmit(
                    if (existingPartId == null) "Nampidirina ao an-tahiry ny $name." else "Nohavaozina ny $name."
                )
                onComplete()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny fitahirizana ny kojakoja.")
            }
            _isBusy.value = false
        }
    }

    fun deletePart(part: SparePart, onComplete: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deletePart(part.id)
                .onSuccess {
                    _counterCart.update { it - part.id }
                    _snackbarMessages.tryEmit("Voafafa ny ${part.name}.")
                    onComplete()
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny famafana kojakoja.")
                }
            _isBusy.value = false
        }
    }

    fun saveExpense(
        existingId: String?,
        title: String,
        category: String,
        amount: Long,
        note: String,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.upsertExpense(existingId, title, category, amount, note)
                .onSuccess {
                    _snackbarMessages.tryEmit(
                        if (existingId == null) "Voatahiry ny fandaniana: $title." else "Nohavaozina ny fandaniana."
                    )
                    onComplete()
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny fitahirizana fandaniana.")
                }
            _isBusy.value = false
        }
    }

    fun deleteExpense(expense: Expense, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteExpense(expense.id)
                .onSuccess {
                    _snackbarMessages.tryEmit("Voafafa ny fandaniana: ${expense.title}.")
                    onComplete()
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny famafana fandaniana.")
                }
        }
    }

    fun importCsv(csvText: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.importCsvRows(csvText)
                .onSuccess { count ->
                    _snackbarMessages.tryEmit("Nampidirina ny kojakoja $count avy amin'ny CSV.")
                    onComplete()
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny fampidirana CSV.")
                }
            _isBusy.value = false
        }
    }

    fun importShareLink(rawLink: String, replaceExisting: Boolean, onComplete: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.importShareLink(rawLink, replaceExisting)
                .onSuccess { (partsCount, expCount) ->
                    _pendingImportLink.value = null
                    _snackbarMessages.tryEmit("Nampidirina: kojakoja $partsCount sy fandaniana $expCount.")
                    onComplete()
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy mety ilay rohy na kaody nampidirina.")
                }
            _isBusy.value = false
        }
    }

    private companion object {
        const val TAG = "InventoryVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
