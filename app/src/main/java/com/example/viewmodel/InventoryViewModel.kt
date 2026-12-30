package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupManager
import com.example.data.CloudSyncManager
import com.example.data.CounterBatchItem
import com.example.data.CounterMode
import com.example.data.DeviceSessionInfo
import com.example.data.InventoryRepository
import com.example.data.LicenseManager
import com.example.data.SaleReceipt
import com.example.data.ShareLinkHelper
import com.example.data.ShopSettings
import com.example.data.ShopSettingsManager
import com.example.model.Expense
import com.example.model.ExpenseCategory
import com.example.model.MovementType
import com.example.model.PartCategory
import com.example.model.ProductUnit
import com.example.model.ShopType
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
    val profitMarginPercent: Double,
    val totalSalesRevenue: Long,
    val salesCapitalReturned: Long,
    val realizedSalesProfit: Long,
    val soldGrowthPercent: Double,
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
    private val settingsManager: ShopSettingsManager,
    private val cloudSyncManager: CloudSyncManager?,
    val currentUserId: String?,
    val displayName: String,
    val userEmail: String,
) : ViewModel() {

    val isCloudSignedIn: Boolean get() = cloudSyncManager != null && !currentUserId.isNullOrBlank()

    val shopSettings: StateFlow<ShopSettings> = settingsManager.settings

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

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isOnline = MutableStateFlow(cloudSyncManager?.isOnline() == true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _lastReceipt = MutableStateFlow<SaleReceipt?>(null)
    val lastReceipt: StateFlow<SaleReceipt?> = _lastReceipt.asStateFlow()

    private val _pendingImportLink = MutableStateFlow<String?>(null)
    val pendingImportLink: StateFlow<String?> = _pendingImportLink.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _sessionRegistered = MutableStateFlow(false)
    private var initialLoadDone = false

    val isDeviceRevoked: StateFlow<Boolean> = if (cloudSyncManager != null && !currentUserId.isNullOrBlank()) {
        combine(
            _sessionRegistered,
            cloudSyncManager.observeCurrentDeviceRevoked(currentUserId),
        ) { registered, revoked ->
            registered && revoked
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = false,
        )
    } else {
        MutableStateFlow(false).asStateFlow()
    }

    val activeDevices: StateFlow<List<DeviceSessionInfo>> = if (cloudSyncManager != null && !currentUserId.isNullOrBlank()) {
        cloudSyncManager
            .observeActiveDevices(currentUserId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )
    } else {
        MutableStateFlow(emptyList<DeviceSessionInfo>()).asStateFlow()
    }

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

    val overviewStats: StateFlow<InventoryOverviewStats?> = combine(
        partsState,
        movementsState,
    ) { pState, mState ->
        val parts = (pState as? UiState.Success)?.data ?: return@combine null
        val movements = (mState as? UiState.Success)?.data ?: emptyList()
        val totalCost = parts.sumOf { it.totalCostValue }
        val totalRetail = parts.sumOf { it.totalRetailValue }
        val projectedProfit = totalRetail - totalCost
        val marginPct = if (totalCost > 0L) (projectedProfit.toDouble() / totalCost.toDouble()) * 100.0 else 0.0
        val saleMovements = movements.filter { it.movementType == MovementType.SALE }
        val totalSales = saleMovements.sumOf { it.totalAmount }
        val partsById = parts.associateBy { it.id }
        val salesCapital = saleMovements.sumOf { m ->
            val qty = kotlin.math.abs(m.quantityDelta)
            val buyPrice = partsById[m.partId]?.purchasePrice ?: 0L
            qty * buyPrice
        }
        val realizedProfit = totalSales - salesCapital
        val soldGrowthPct = if (totalCost > 0L) (totalSales.toDouble() / totalCost.toDouble()) * 100.0 else 0.0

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
            projectedProfit = projectedProfit,
            profitMarginPercent = marginPct,
            totalSalesRevenue = totalSales,
            salesCapitalReturned = salesCapital,
            realizedSalesProfit = realizedProfit,
            soldGrowthPercent = soldGrowthPct,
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
            try {
                val sync = cloudSyncManager
                val uid = currentUserId
                val lastUid = settingsManager.getLastSignedInUid()
                val switchedAccount = !uid.isNullOrBlank() && lastUid.isNotBlank() && lastUid != uid
                if (switchedAccount) {
                    repository.clearAllLocalData()
                    settingsManager.updateLastSync(0L)
                }
                if (!uid.isNullOrBlank()) {
                    settingsManager.setLastSignedInUid(uid)
                }
                if (sync != null && !uid.isNullOrBlank() && sync.isOnline()) {
                    sync.registerDeviceAndEnforceLimit(uid)
                        .onSuccess { evicted ->
                            _sessionRegistered.value = true
                            if (evicted > 0) {
                                _snackbarMessages.tryEmit("Nakatona ny finday taloha ($evicted) satria tafiditra mihoatra ny 3.")
                            }
                        }
                    flushPendingCloudDeletes(sync)
                    val cloudPull = sync.pullAllFromCloud()
                    val cloudData = cloudPull.getOrNull()
                    if (cloudData != null && (cloudData.parts.isNotEmpty() || cloudData.movements.isNotEmpty() || cloudData.expenses.isNotEmpty())) {
                        repository.mergeCloudSnapshot(cloudData)
                    }
                    pushToCloudQuietly()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Init sync error", e)
            } finally {
                initialLoadDone = true
                _isBusy.value = false
            }
        }

        // Observe connectivity for auto-sync whenever data comes back online (only when signed in)
        val sync = cloudSyncManager
        val uid = currentUserId
        if (sync != null && !uid.isNullOrBlank()) {
            viewModelScope.launch {
                try {
                    sync.observeNetworkAvailable().collect { available ->
                        val wasOffline = !_isOnline.value
                        _isOnline.value = available
                        if (available && wasOffline && initialLoadDone) {
                            if (!_sessionRegistered.value) {
                                sync.registerDeviceAndEnforceLimit(uid)
                                    .onSuccess { _sessionRegistered.value = true }
                            }
                            pushToCloudQuietly()
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Network observer error", e)
                }
            }
        }
    }

    suspend fun prepareSignOutCleanup() {
        val sync = cloudSyncManager ?: return
        val uid = currentUserId ?: return
        if (sync.isOnline()) {
            sync.deactivateCurrentDevice(uid)
        }
    }

    private fun pushToCloudQuietly() {
        val sync = cloudSyncManager ?: return
        if (!sync.isOnline() || _isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            val parts = repository.getAllPartsOnce()
            val movements = repository.getAllMovementsOnce()
            val expenses = repository.getAllExpensesOnce()
            sync.pushAllToCloud(parts, movements, expenses, displayName)
            _isSyncing.value = false
        }
    }

    private suspend fun flushPendingCloudDeletes(sync: CloudSyncManager) {
        for (movId in repository.getPendingDeletedMovements()) {
            sync.deleteMovementInCloud(movId, null)
                .onSuccess { repository.markMovementDeletedInCloud(movId) }
        }
        for (partId in repository.getPendingDeletedParts()) {
            sync.deletePartInCloud(partId)
                .onSuccess { repository.markPartDeletedInCloud(partId) }
        }
        for (expId in repository.getPendingDeletedExpenses()) {
            sync.deleteExpenseInCloud(expId)
                .onSuccess { repository.markExpenseDeletedInCloud(expId) }
        }
    }

    fun syncNow() {
        val sync = cloudSyncManager
        if (sync == null) {
            _snackbarMessages.tryEmit("Offline aloha. Midira amin'ny Gmail ao amin'ny Paramètres raha hanao sync.")
            return
        }
        if (!sync.isOnline()) {
            _snackbarMessages.tryEmit("Tsy misy aterineto (Offline) izao. Voatahiry ao anaty finday ny data.")
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            flushPendingCloudDeletes(sync)
            val pull = sync.pullAllFromCloud()
            pull.getOrNull()?.let { repository.mergeCloudSnapshot(it) }
            val parts = repository.getAllPartsOnce()
            val movements = repository.getAllMovementsOnce()
            val expenses = repository.getAllExpensesOnce()
            sync.pushAllToCloud(parts, movements, expenses, displayName)
                .onSuccess {
                    _snackbarMessages.tryEmit("Voatahiry sy nifanaraka tamin'ny kaonty Gmail ny tahiry!")
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny fampifanarahana Gmail.")
                }
            _isSyncing.value = false
        }
    }

    fun updateSearchQuery(query: String) { _searchQuery.value = query }
    fun selectFilter(filter: StockFilter) { _selectedFilter.value = filter }
    fun selectCategory(category: PartCategory?) { _selectedCategory.value = category }
    fun selectExpenseCategory(category: ExpenseCategory?) { _selectedExpenseCategory.value = category }
    fun applyQuickFilter(filter: StockFilter, category: PartCategory? = null) {
        _selectedFilter.value = filter
        _selectedCategory.value = category
    }
    fun selectSortOption(option: SortOption) { _sortOption.value = option }
    fun setCounterMode(mode: CounterMode) { _counterMode.value = mode }
    fun onIncomingShareLink(link: String) { _pendingImportLink.value = link }
    fun dismissPendingImportLink() { _pendingImportLink.value = null }
    fun dismissReceipt() { _lastReceipt.value = null }
    fun showReceipt(receipt: SaleReceipt) { _lastReceipt.value = receipt }

    fun updateCartQuantity(partId: String, delta: Long) {
        _counterCart.update { current ->
            val existing = current[partId] ?: 0L
            val updated = (existing + delta).coerceAtLeast(0L)
            if (updated == 0L) current - partId else current + (partId to updated)
        }
    }

    fun setCartQuantity(partId: String, quantity: Long) {
        _counterCart.update { current ->
            val clamped = quantity.coerceIn(0L, 100000L)
            if (clamped == 0L) current - partId else current + (partId to clamped)
        }
    }

    fun clearCart() { _counterCart.value = emptyMap() }

    fun onQrCodeScannedForCart(rawCode: String): Boolean {
        val parts = (partsState.value as? UiState.Success)?.data ?: return false
        val trimmed = rawCode.trim()
        val matched = when {
            trimmed.startsWith("${ShareLinkHelper.SCHEME}://", ignoreCase = true) -> {
                val bundle = ShareLinkHelper.parseShareLinkOrCode(trimmed).getOrNull()
                val first = bundle?.parts?.firstOrNull()
                if (first != null) {
                    parts.firstOrNull {
                        it.name.equals(first.name, ignoreCase = true) ||
                            (first.refCode.isNotBlank() && it.refCode.equals(first.refCode, ignoreCase = true))
                    }
                } else null
            }
            else -> {
                parts.firstOrNull {
                    it.id.equals(trimmed, ignoreCase = true) ||
                        (it.refCode.isNotBlank() && it.refCode.equals(trimmed, ignoreCase = true)) ||
                        it.name.equals(trimmed, ignoreCase = true)
                }
            }
        }
        return if (matched != null) {
            updateCartQuantity(matched.id, 1L)
            _snackbarMessages.tryEmit("Nampidirina tao anaty harona: ${matched.name}")
            true
        } else {
            _snackbarMessages.tryEmit("Tsy hita ao an-tahiry io QR code io: ${trimmed.take(30)}")
            false
        }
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
                .onSuccess { receipt ->
                    _counterCart.value = emptyMap()
                    if (mode == CounterMode.SALE) {
                        _lastReceipt.value = receipt
                        _snackbarMessages.tryEmit("Varotra voasoratra! Afaka manao printsy 57mm.")
                    } else {
                        _snackbarMessages.tryEmit("Famerenana stock voasoratra ho an'ny kojakoja ${entries.size}.")
                    }
                    pushToCloudQuietly()
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny fanoratana ny hetsika.")
                }
            _isBusy.value = false
        }
    }

    fun voidMovementWithin24h(movement: StockMovement) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.voidMovementWithin24h(movement.id)
                .onSuccess { restoredPart ->
                    _snackbarMessages.tryEmit("Voafafa ny varotra: naverina ny stock ${movement.partName}.")
                    val sync = cloudSyncManager
                    if (sync != null && sync.isOnline()) {
                        sync.deleteMovementInCloud(movement.id, restoredPart)
                            .onSuccess { repository.markMovementDeletedInCloud(movement.id) }
                    }
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy azo fafana io hetsika io.")
                }
            _isBusy.value = false
        }
    }

    fun quickAdjustStock(part: SparePart, delta: Long, type: MovementType, note: String = "") {
        viewModelScope.launch {
            repository.adjustSinglePartStock(part, delta, type, note)
                .onSuccess {
                    val action = if (delta < 0) "Lafo" else "Nampiana"
                    _snackbarMessages.tryEmit("$action ${kotlin.math.abs(delta)} ${part.displayUnit} × ${part.name}")
                    pushToCloudQuietly()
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
        unit: String = ProductUnit.PIECE.code,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.upsertPart(
                existingPartId, refCode, name, category, quantity, purchasePrice, sellingPrice, lowStockThreshold, unit,
            ).onSuccess {
                _snackbarMessages.tryEmit(
                    if (existingPartId == null) "Nampidirina ao an-tahiry ny $name." else "Nohavaozina ny $name."
                )
                pushToCloudQuietly()
                onComplete()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny fitahirizana ny entana.")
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
                    val sync = cloudSyncManager
                    if (sync != null && sync.isOnline()) {
                        sync.deletePartInCloud(part.id)
                            .onSuccess { repository.markPartDeletedInCloud(part.id) }
                    }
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
                    pushToCloudQuietly()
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
                    val sync = cloudSyncManager
                    if (sync != null && sync.isOnline()) {
                        sync.deleteExpenseInCloud(expense.id)
                            .onSuccess { repository.markExpenseDeletedInCloud(expense.id) }
                    }
                    _snackbarMessages.tryEmit("Voafafa ny fandaniana: ${expense.title}.")
                    onComplete()
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny famafana fandaniana.")
                }
        }
    }

    fun syncQuietlyOnResume() {
        val sync = cloudSyncManager ?: return
        val uid = currentUserId ?: return
        if (!initialLoadDone || !sync.isOnline() || _isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                if (!_sessionRegistered.value) {
                    sync.registerDeviceAndEnforceLimit(uid)
                        .onSuccess { _sessionRegistered.value = true }
                }
                flushPendingCloudDeletes(sync)
                sync.pullAllFromCloud().getOrNull()?.let { repository.mergeCloudSnapshot(it) }
                val parts = repository.getAllPartsOnce()
                val movements = repository.getAllMovementsOnce()
                val expenses = repository.getAllExpensesOnce()
                sync.pushAllToCloud(parts, movements, expenses, displayName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Resume sync error", e)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun saveShopSettings(shopName: String, phone: String, address: String) {
        settingsManager.updateShopInfo(shopName, phone, address)
        _snackbarMessages.tryEmit("Voatahiry ny mombamomba ny fivarotana.")
        val sync = cloudSyncManager
        if (sync != null && sync.isOnline()) {
            viewModelScope.launch { sync.syncShopProfile(displayName) }
        }
    }

    fun selectPrinter(name: String, address: String) {
        settingsManager.updatePrinter(name, address)
        _snackbarMessages.tryEmit("Printsy Bluetooth voafidy: $name")
    }

    fun saveApkDownloadUrl(url: String) {
        settingsManager.updateApkDownloadUrl(url)
        _snackbarMessages.tryEmit("Voatahiry ny rohy hakana APK!")
    }

    fun saveShopType(shopType: ShopType) {
        settingsManager.updateShopType(shopType)
        _selectedCategory.value = null
        _snackbarMessages.tryEmit("Karazana fivarotana: ${shopType.labelMg}")
    }

    fun loadEpicerieStarter() {
        viewModelScope.launch {
            _isBusy.value = true
            settingsManager.updateShopType(ShopType.EPICERIE)
            repository.seedEpicerieStarter()
                .onSuccess { count ->
                    _snackbarMessages.tryEmit("Nampidirina ny ohatra Épicerie $count (Siramamy, Menaka, Savony...).")
                    pushToCloudQuietly()
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny fampidirana ohatra.")
                }
            _isBusy.value = false
        }
    }

    fun loadSparePartsStarter() {
        viewModelScope.launch {
            _isBusy.value = true
            settingsManager.updateShopType(ShopType.SPARE_PARTS)
            repository.ensureInitialCatalogSeeded()
                .onSuccess { count ->
                    if (count > 0) {
                        _snackbarMessages.tryEmit("Nampidirina ny ohatra Kojakoja $count.")
                        pushToCloudQuietly()
                    } else {
                        _snackbarMessages.tryEmit("Efa misy entana ao an-tahiry.")
                    }
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny fampidirana ohatra.")
                }
            _isBusy.value = false
        }
    }

    fun clearAllLocalDataNow() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.clearAllLocalData()
                .onSuccess {
                    _counterCart.value = emptyMap()
                    settingsManager.updateLastSync(0L)
                    _snackbarMessages.tryEmit("Voafafa tanteraka ny tahiry tao anaty finday (Offline).")
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny famafana tahiry.")
                }
            _isBusy.value = false
        }
    }

    fun activateLicense(rawCode: String): Result<String> {
        val currentCode = settingsManager.settings.value.shortShopCode
        val res = LicenseManager.validateCode(rawCode, currentCode)
        return res.map { validated ->
            settingsManager.updateLicense(validated.code, validated.plan, validated.expiryMillis)
            val sync = cloudSyncManager
            if (sync != null && sync.isOnline()) {
                viewModelScope.launch { sync.syncShopProfile(displayName) }
            }
            "Lisansa voamarina: ${validated.plan.labelMg}"
        }.onSuccess { msg ->
            _snackbarMessages.tryEmit(msg)
        }.onFailure { err ->
            _snackbarMessages.tryEmit(err.localizedMessage ?: "Kaody lisansa tsy mety.")
        }
    }

    suspend fun exportFullBackupJson(): String {
        return BackupManager.encodeToJson(
            settings = settingsManager.settings.value,
            parts = repository.getAllPartsOnce(),
            movements = repository.getAllMovementsOnce(),
            expenses = repository.getAllExpensesOnce(),
        )
    }

    fun restoreFullBackupJson(rawJson: String, replaceAll: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val decoded = BackupManager.decodeFromJson(rawJson)
            decoded.onSuccess { bundle ->
                repository.restoreFromBackup(bundle, replaceAll)
                    .onSuccess {
                        if (bundle.shopName.isNotBlank()) {
                            settingsManager.updateShopInfo(bundle.shopName, bundle.phone, bundle.address)
                        }
                        pushToCloudQuietly()
                        _snackbarMessages.tryEmit("Naverina soa aman-tsara: kojakoja ${bundle.parts.size}, fandaniana ${bundle.expenses.size}.")
                    }
                    .onFailure { err ->
                        _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny famerenana backup.")
                    }
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Rakitra backup tsy mety.")
            }
            _isBusy.value = false
        }
    }

    fun deleteGmailCloudData(alsoClearLocal: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val sync = cloudSyncManager
            if (sync == null) {
                _snackbarMessages.tryEmit("Mila miditra Gmail aloha vao afaka mamafa ny tahiry Gmail.")
            } else if (sync.isOnline()) {
                sync.deleteAllCloudData()
                    .onSuccess { count ->
                        if (alsoClearLocal) repository.clearAllLocalData()
                        _snackbarMessages.tryEmit("Voafafa ny tahiry tao anaty Gmail ($count).")
                    }
                    .onFailure { err ->
                        _snackbarMessages.tryEmit(err.localizedMessage ?: "Tsy nahomby ny famafana tahiry Gmail.")
                    }
            } else {
                _snackbarMessages.tryEmit("Mila aterineto vao afaka mamafa ny tahiry ao anaty Gmail.")
            }
            _isBusy.value = false
        }
    }

    fun importCsv(csvText: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.importCsvRows(csvText)
                .onSuccess { count ->
                    _snackbarMessages.tryEmit("Nampidirina ny kojakoja $count avy amin'ny CSV.")
                    pushToCloudQuietly()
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
                    pushToCloudQuietly()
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
