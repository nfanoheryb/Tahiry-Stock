package com.example.data

import android.content.Context
import androidx.room.withTransaction
import com.example.model.Expense
import com.example.model.MovementType
import com.example.model.PartCategory
import com.example.model.ProductUnit
import com.example.model.SparePart
import com.example.model.StockMovement
import com.example.model.classifyPartCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import kotlin.math.abs

enum class CounterMode {
    SALE,
    RESTOCK,
}

data class CounterBatchItem(
    val part: SparePart,
    val quantity: Long,
)

class InventoryRepository(
    private val context: Context,
    private val db: AppDatabase = AppDatabase.getInstance(context),
) {
    private val prefs = context.applicationContext.getSharedPreferences("tahiry_stock_prefs", Context.MODE_PRIVATE)
    private val partDao = db.sparePartDao()
    private val movementDao = db.stockMovementDao()
    private val expenseDao = db.expenseDao()

    fun observeParts(): Flow<List<SparePart>> =
        partDao.observeAllParts().map { list -> list.map { it.toModel() } }

    fun observeMovements(): Flow<List<StockMovement>> =
        movementDao.observeRecentMovements().map { list -> list.map { it.toModel() } }

    fun observeExpenses(): Flow<List<Expense>> =
        expenseDao.observeAllExpenses().map { list -> list.map { it.toModel() } }

    suspend fun ensureInitialCatalogSeeded(): Result<Int> {
        return try {
            val alreadySeeded = prefs.getBoolean(KEY_CATALOG_SEEDED, false)
            if (alreadySeeded) return Result.success(0)

            val existingCount = partDao.countParts()
            if (existingCount > 0) {
                prefs.edit().putBoolean(KEY_CATALOG_SEEDED, true).apply()
                return Result.success(0)
            }

            val now = System.currentTimeMillis()
            val seedEntities = InitialCatalog.defaultPartsFromSeed().map { item ->
                SparePartEntity(
                    id = UUID.randomUUID().toString(),
                    refCode = item.refCode,
                    name = item.name,
                    category = classifyPartCategory(item.name).label,
                    quantity = item.quantity,
                    purchasePrice = item.purchasePrice,
                    sellingPrice = item.sellingPrice,
                    lowStockThreshold = 5L,
                    createdAt = now,
                    updatedAt = now,
                )
            }
            partDao.insertAllParts(seedEntities)
            prefs.edit().putBoolean(KEY_CATALOG_SEEDED, true).apply()
            Result.success(seedEntities.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun seedEpicerieStarter(): Result<Int> {
        return try {
            val now = System.currentTimeMillis()
            val items = listOf(
                Triple("EP-001", "Siramamy", Triple(PartCategory.GROCERY_STAPLE.label, ProductUnit.KG.code, Triple(25L, 4200L, 4800L))),
                Triple("EP-002", "Menaka", Triple(PartCategory.OIL_SPICES.label, ProductUnit.LITER.code, Triple(12L, 8500L, 9500L))),
                Triple("EP-003", "Savony", Triple(PartCategory.SOAP_CLEANING.label, ProductUnit.PIECE.code, Triple(30L, 1200L, 1500L))),
                Triple("EP-004", "Vary", Triple(PartCategory.GROCERY_STAPLE.label, ProductUnit.KG.code, Triple(50L, 2800L, 3200L))),
                Triple("EP-005", "Sira", Triple(PartCategory.GROCERY_STAPLE.label, ProductUnit.PACK.code, Triple(20L, 500L, 700L))),
                Triple("EP-006", "Rano 1.5L", Triple(PartCategory.BEVERAGES.label, ProductUnit.BOTTLE.code, Triple(18L, 2000L, 2500L))),
            )
            val entities = items.map { (ref, name, meta) ->
                val (cat, unit, nums) = meta
                val (qty, buy, sell) = nums
                SparePartEntity(
                    id = UUID.randomUUID().toString(),
                    refCode = ref,
                    name = name,
                    category = cat,
                    quantity = qty,
                    purchasePrice = buy,
                    sellingPrice = sell,
                    lowStockThreshold = 5L,
                    createdAt = now,
                    updatedAt = now,
                    unit = unit,
                )
            }
            partDao.insertAllParts(entities)
            prefs.edit().putBoolean(KEY_CATALOG_SEEDED, true).apply()
            Result.success(entities.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertPart(
        existingPartId: String?,
        refCode: String,
        name: String,
        category: String,
        quantity: Long,
        purchasePrice: Long,
        sellingPrice: Long,
        lowStockThreshold: Long,
        unit: String = ProductUnit.PIECE.code,
    ): Result<Unit> {
        val cleanRef = refCode.trim()
        val cleanName = name.trim()
        val cleanCategory = category.trim()
        val cleanUnit = ProductUnit.normalize(unit)
        return try {
            require(cleanName.length in 1..120) { "Ny anaran'ny entana dia tsy maintsy 1 hatramin'ny 120 tarehintsoratra." }
            require(cleanRef.length <= 40) { "Ny laharana (n°) dia tsy mahazo mihoatra ny 40 tarehintsoratra." }
            require(cleanCategory.length in 1..50) { "Ny sokajy dia tsy maintsy 1 hatramin'ny 50 tarehintsoratra." }
            require(quantity in -100000L..10000000L) { "Tsy ara-dalàna ny isany nampidirina." }
            require(purchasePrice in 0L..1000000000L) { "Ny vidiny ividianana dia tsy maintsy >= 0." }
            require(sellingPrice in 0L..1000000000L) { "Ny vidiny ivarotana dia tsy maintsy >= 0." }
            require(lowStockThreshold in 0L..10000L) { "Ny fetra kely stock dia 0..10000." }

            val now = System.currentTimeMillis()
            if (existingPartId.isNullOrBlank()) {
                partDao.insertPart(
                    SparePartEntity(
                        id = UUID.randomUUID().toString(),
                        refCode = cleanRef,
                        name = cleanName,
                        category = cleanCategory,
                        quantity = quantity,
                        purchasePrice = purchasePrice,
                        sellingPrice = sellingPrice,
                        lowStockThreshold = lowStockThreshold,
                        createdAt = now,
                        updatedAt = now,
                        unit = cleanUnit,
                    )
                )
            } else {
                val existing = partDao.getPartById(existingPartId)
                partDao.insertPart(
                    SparePartEntity(
                        id = existingPartId,
                        refCode = cleanRef,
                        name = cleanName,
                        category = cleanCategory,
                        quantity = quantity,
                        purchasePrice = purchasePrice,
                        sellingPrice = sellingPrice,
                        lowStockThreshold = lowStockThreshold,
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now,
                        unit = cleanUnit,
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adjustSinglePartStock(
        part: SparePart,
        delta: Long,
        type: MovementType,
        note: String,
    ): Result<Unit> {
        return try {
            require(part.id.isNotBlank()) { "Tsy misy ID ny kojakoja." }
            require(delta != 0L) { "Tsy mahazo atao 0 ny fiovana stock." }
            val newQty = part.quantity + delta
            require(newQty in -100000L..10000000L) { "Tsy ara-dalàna ny isany vokatr'izany." }

            val unitPrice = when (type) {
                MovementType.SALE -> part.sellingPrice
                MovementType.RESTOCK -> part.purchasePrice
                MovementType.ADJUSTMENT -> part.purchasePrice
            }.coerceIn(0L, 1000000000L)

            val totalAmount = (abs(delta) * unitPrice).coerceIn(0L, 100000000000L)
            val now = System.currentTimeMillis()

            db.withTransaction {
                partDao.incrementStock(part.id, delta, now)
                movementDao.insertMovement(
                    StockMovementEntity(
                        id = UUID.randomUUID().toString(),
                        partId = part.id,
                        partName = part.name.take(120),
                        type = type.name,
                        quantityDelta = delta,
                        unitPrice = unitPrice,
                        totalAmount = totalAmount,
                        note = note.trim().take(200),
                        createdAt = now,
                        unit = part.displayUnit,
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getAllPartsOnce(): List<SparePart> =
        partDao.getAllPartsOnce().map { it.toModel() }

    suspend fun getAllMovementsOnce(): List<StockMovement> =
        movementDao.getAllMovementsOnce().map { it.toModel() }

    suspend fun getAllExpensesOnce(): List<Expense> =
        expenseDao.getAllExpensesOnce().map { it.toModel() }

    suspend fun commitCounterBatch(
        entries: List<CounterBatchItem>,
        mode: CounterMode,
        note: String,
    ): Result<SaleReceipt> {
        return try {
            require(entries.isNotEmpty()) { "Mbola tsy misy kojakoja voafidy." }
            val cleanNote = note.trim().take(200)
            val movType = if (mode == CounterMode.SALE) MovementType.SALE else MovementType.RESTOCK
            val now = System.currentTimeMillis()
            val receiptItems = mutableListOf<ReceiptLineItem>()
            val receiptId = UUID.randomUUID().toString()

            db.withTransaction {
                for (entry in entries) {
                    if (entry.quantity <= 0L) continue
                    val delta = if (mode == CounterMode.SALE) -entry.quantity else entry.quantity
                    val newQty = entry.part.quantity + delta
                    require(newQty in -100000L..10000000L) {
                        "Tsy ara-dalàna ny isany ho an'ny ${entry.part.name}"
                    }
                    val unitPrice = if (mode == CounterMode.SALE) {
                        entry.part.sellingPrice
                    } else {
                        entry.part.purchasePrice
                    }.coerceIn(0L, 1000000000L)
                    val totalAmount = (entry.quantity * unitPrice).coerceIn(0L, 100000000000L)

                    partDao.incrementStock(entry.part.id, delta, now)
                    movementDao.insertMovement(
                        StockMovementEntity(
                            id = UUID.randomUUID().toString(),
                            partId = entry.part.id,
                            partName = entry.part.name.take(120),
                            type = movType.name,
                            quantityDelta = delta,
                            unitPrice = unitPrice,
                            totalAmount = totalAmount,
                            note = cleanNote,
                            createdAt = now,
                            unit = entry.part.displayUnit,
                        )
                    )
                    receiptItems.add(
                        ReceiptLineItem(
                            name = entry.part.name,
                            quantity = entry.quantity,
                            unitPrice = unitPrice,
                            unit = entry.part.displayUnit,
                        )
                    )
                }
            }
            require(receiptItems.isNotEmpty()) { "Tsy misy kojakoja mihoatra ny 0 ao anaty harona." }
            Result.success(
                SaleReceipt(
                    receiptId = receiptId,
                    createdAtMillis = now,
                    items = receiptItems,
                    note = cleanNote,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun voidMovementWithin24h(movementId: String): Result<SparePart?> {
        return try {
            val existing = movementDao.getMovementById(movementId)
                ?: error("Tsy hita io hetsika io.")
            val ageMillis = System.currentTimeMillis() - existing.createdAt
            require(ageMillis <= TWENTY_FOUR_HOURS_MILLIS) {
                "Tsy azo fafana intsony: nihoatra ny 24 ora ity varotra ity."
            }

            var updatedPart: SparePart? = null
            val now = System.currentTimeMillis()
            db.withTransaction {
                val part = partDao.getPartById(existing.partId)
                if (part != null) {
                    val restoredQty = (part.quantity - existing.quantityDelta).coerceIn(-100000L, 10000000L)
                    partDao.incrementStock(part.id, -existing.quantityDelta, now)
                    updatedPart = part.copy(quantity = restoredQty, updatedAt = now).toModel()
                }
                movementDao.deleteMovementById(movementId)
            }
            addPendingDelete(KEY_PENDING_DELETED_MOVEMENTS, movementId)
            Result.success(updatedPart)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePart(partId: String): Result<Unit> {
        return try {
            require(partId.isNotBlank()) { "Tsy misy ID ny kojakoja." }
            partDao.deletePartById(partId)
            addPendingDelete(KEY_PENDING_DELETED_PARTS, partId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertExpense(
        existingId: String?,
        title: String,
        category: String,
        amount: Long,
        note: String,
    ): Result<Unit> {
        return try {
            val cleanTitle = title.trim()
            val cleanNote = note.trim().take(200)
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 120) {
                "Tsy maintsy asiana anarana ny fandaniana."
            }
            require(amount > 0L && amount <= 1000000000L) {
                "Ny lelavola dia tsy maintsy mihoatra ny 0 Ar."
            }
            val now = System.currentTimeMillis()
            expenseDao.insertExpense(
                ExpenseEntity(
                    id = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                    title = cleanTitle,
                    category = category.trim().ifBlank { "Hafa" }.take(50),
                    amount = amount,
                    note = cleanNote,
                    createdAt = now,
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        return try {
            expenseDao.deleteExpenseById(expenseId)
            addPendingDelete(KEY_PENDING_DELETED_EXPENSES, expenseId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun mergeCloudSnapshot(snapshot: CloudSnapshotData): Result<Unit> {
        return try {
            val deletedParts = getPendingDeletedParts()
            val deletedMovs = getPendingDeletedMovements()
            val deletedExps = getPendingDeletedExpenses()
            db.withTransaction {
                val localPartsById = partDao.getAllPartsOnce().associateBy { it.id }
                val partsToUpsert = mutableListOf<SparePartEntity>()
                for (cloudPart in snapshot.parts) {
                    if (cloudPart.id in deletedParts) continue
                    val local = localPartsById[cloudPart.id]
                    if (local == null || cloudPart.updatedAt > local.updatedAt) {
                        partsToUpsert.add(
                            SparePartEntity(
                                id = cloudPart.id,
                                refCode = cloudPart.refCode,
                                name = cloudPart.name,
                                category = cloudPart.category,
                                quantity = cloudPart.quantity,
                                purchasePrice = cloudPart.purchasePrice,
                                sellingPrice = cloudPart.sellingPrice,
                                lowStockThreshold = cloudPart.lowStockThreshold,
                                createdAt = cloudPart.createdAt,
                                updatedAt = cloudPart.updatedAt,
                                unit = cloudPart.displayUnit,
                            )
                        )
                    }
                }
                if (partsToUpsert.isNotEmpty()) {
                    partDao.insertAllParts(partsToUpsert)
                    prefs.edit().putBoolean(KEY_CATALOG_SEEDED, true).apply()
                }

                if (snapshot.movements.isNotEmpty()) {
                    val localMovIds = movementDao.getAllMovementsOnce().map { it.id }.toSet()
                    val newMovs = snapshot.movements
                        .filter { it.id !in localMovIds && it.id !in deletedMovs }
                        .map { m ->
                            StockMovementEntity(
                                id = m.id,
                                partId = m.partId,
                                partName = m.partName,
                                type = m.type,
                                quantityDelta = m.quantityDelta,
                                unitPrice = m.unitPrice,
                                totalAmount = m.totalAmount,
                                note = m.note,
                                createdAt = m.createdAt,
                                unit = m.displayUnit,
                            )
                        }
                    if (newMovs.isNotEmpty()) movementDao.insertAllMovements(newMovs)
                }

                if (snapshot.expenses.isNotEmpty()) {
                    val expEntities = snapshot.expenses
                        .filter { it.id !in deletedExps }
                        .map { e ->
                            ExpenseEntity(
                                id = e.id,
                                title = e.title,
                                category = e.category,
                                amount = e.amount,
                                note = e.note,
                                createdAt = e.createdAt,
                            )
                        }
                    if (expEntities.isNotEmpty()) expenseDao.insertAllExpenses(expEntities)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreFromBackup(bundle: FullBackupBundle, replaceAll: Boolean): Result<Unit> {
        return try {
            db.withTransaction {
                if (replaceAll) {
                    partDao.clearAllParts()
                    movementDao.clearAllMovements()
                    expenseDao.clearAllExpenses()
                }
                if (bundle.parts.isNotEmpty()) {
                    partDao.insertAllParts(bundle.parts.map { p ->
                        SparePartEntity(
                            id = p.id,
                            refCode = p.refCode,
                            name = p.name,
                            category = p.category,
                            quantity = p.quantity,
                            purchasePrice = p.purchasePrice,
                            sellingPrice = p.sellingPrice,
                            lowStockThreshold = p.lowStockThreshold,
                            createdAt = p.createdAt,
                            updatedAt = p.updatedAt,
                            unit = p.displayUnit,
                        )
                    })
                    prefs.edit().putBoolean(KEY_CATALOG_SEEDED, true).apply()
                }
                if (bundle.movements.isNotEmpty()) {
                    movementDao.insertAllMovements(bundle.movements.map { m ->
                        StockMovementEntity(
                            id = m.id,
                            partId = m.partId,
                            partName = m.partName,
                            type = m.type,
                            quantityDelta = m.quantityDelta,
                            unitPrice = m.unitPrice,
                            totalAmount = m.totalAmount,
                            note = m.note,
                            createdAt = m.createdAt,
                            unit = m.displayUnit,
                        )
                    })
                }
                if (bundle.expenses.isNotEmpty()) {
                    expenseDao.insertAllExpenses(bundle.expenses.map { e ->
                        ExpenseEntity(
                            id = e.id,
                            title = e.title,
                            category = e.category,
                            amount = e.amount,
                            note = e.note,
                            createdAt = e.createdAt,
                        )
                    })
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearAllLocalData(): Result<Unit> {
        return try {
            db.withTransaction {
                partDao.clearAllParts()
                movementDao.clearAllMovements()
                expenseDao.clearAllExpenses()
            }
            prefs.edit()
                .putBoolean(KEY_CATALOG_SEEDED, false)
                .remove(KEY_PENDING_DELETED_MOVEMENTS)
                .remove(KEY_PENDING_DELETED_PARTS)
                .remove(KEY_PENDING_DELETED_EXPENSES)
                .apply()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getPendingDeletedMovements(): Set<String> =
        prefs.getStringSet(KEY_PENDING_DELETED_MOVEMENTS, emptySet())?.toSet() ?: emptySet()

    fun getPendingDeletedParts(): Set<String> =
        prefs.getStringSet(KEY_PENDING_DELETED_PARTS, emptySet())?.toSet() ?: emptySet()

    fun getPendingDeletedExpenses(): Set<String> =
        prefs.getStringSet(KEY_PENDING_DELETED_EXPENSES, emptySet())?.toSet() ?: emptySet()

    fun markMovementDeletedInCloud(id: String) = removePendingDelete(KEY_PENDING_DELETED_MOVEMENTS, id)
    fun markPartDeletedInCloud(id: String) = removePendingDelete(KEY_PENDING_DELETED_PARTS, id)
    fun markExpenseDeletedInCloud(id: String) = removePendingDelete(KEY_PENDING_DELETED_EXPENSES, id)

    private fun addPendingDelete(key: String, id: String) {
        if (id.isBlank()) return
        val updated = (prefs.getStringSet(key, emptySet()) ?: emptySet()).toMutableSet()
        updated.add(id)
        prefs.edit().putStringSet(key, updated).apply()
    }

    private fun removePendingDelete(key: String, id: String) {
        val current = prefs.getStringSet(key, null) ?: return
        if (id !in current) return
        val updated = current.toMutableSet()
        updated.remove(id)
        prefs.edit().putStringSet(key, updated).apply()
    }

    suspend fun importCsvRows(csvText: String): Result<Int> {
        return try {
            val parsed = InitialCatalog.parseCsv(csvText)
            require(parsed.isNotEmpty()) { "Tsy misy andalana kojakoja marina hita tao amin'ny CSV." }
            val now = System.currentTimeMillis()
            val entities = parsed.map { row ->
                SparePartEntity(
                    id = UUID.randomUUID().toString(),
                    refCode = row.refCode,
                    name = row.name,
                    category = classifyPartCategory(row.name).label,
                    quantity = row.quantity,
                    purchasePrice = row.purchasePrice,
                    sellingPrice = row.sellingPrice,
                    lowStockThreshold = 5L,
                    createdAt = now,
                    updatedAt = now,
                )
            }
            partDao.insertAllParts(entities)
            prefs.edit().putBoolean(KEY_CATALOG_SEEDED, true).apply()
            Result.success(entities.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importShareLink(rawLinkOrCode: String, replaceExisting: Boolean = false): Result<Pair<Int, Int>> {
        return try {
            val payload = ShareLinkHelper.parseShareLinkOrCode(rawLinkOrCode).getOrThrow()
            val now = System.currentTimeMillis()
            db.withTransaction {
                if (replaceExisting && payload.parts.isNotEmpty()) {
                    partDao.clearAllParts()
                }
                if (payload.parts.isNotEmpty()) {
                    val partEntities = payload.parts.map { row ->
                        SparePartEntity(
                            id = UUID.randomUUID().toString(),
                            refCode = row.refCode,
                            name = row.name,
                            category = classifyPartCategory(row.name).label,
                            quantity = row.quantity,
                            purchasePrice = row.purchasePrice,
                            sellingPrice = row.sellingPrice,
                            lowStockThreshold = 5L,
                            createdAt = now,
                            updatedAt = now,
                        )
                    }
                    partDao.insertAllParts(partEntities)
                    prefs.edit().putBoolean(KEY_CATALOG_SEEDED, true).apply()
                }
                if (payload.expenses.isNotEmpty()) {
                    val expenseEntities = payload.expenses.map { exp ->
                        ExpenseEntity(
                            id = UUID.randomUUID().toString(),
                            title = exp.title,
                            category = exp.category,
                            amount = exp.amount,
                            note = exp.note,
                            createdAt = exp.createdAt,
                        )
                    }
                    expenseDao.insertAllExpenses(expenseEntities)
                }
            }
            Result.success(payload.parts.size to payload.expenses.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val TWENTY_FOUR_HOURS_MILLIS = 24L * 60L * 60L * 1000L
        private const val KEY_CATALOG_SEEDED = "catalog_seeded_v1"
        private const val KEY_PENDING_DELETED_MOVEMENTS = "pending_deleted_movements_v1"
        private const val KEY_PENDING_DELETED_PARTS = "pending_deleted_parts_v1"
        private const val KEY_PENDING_DELETED_EXPENSES = "pending_deleted_expenses_v1"
    }
}
