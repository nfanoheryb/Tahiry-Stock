package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.Expense
import com.example.model.ProductUnit
import com.example.model.SparePart
import com.example.model.StockMovement
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "parts")
data class SparePartEntity(
    @PrimaryKey val id: String,
    val refCode: String,
    val name: String,
    val category: String,
    val quantity: Long,
    val purchasePrice: Long,
    val sellingPrice: Long,
    val lowStockThreshold: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val unit: String = ProductUnit.PIECE.code,
) {
    fun toModel(): SparePart = SparePart(
        id = id,
        refCode = refCode,
        name = name,
        category = category,
        quantity = quantity,
        purchasePrice = purchasePrice,
        sellingPrice = sellingPrice,
        lowStockThreshold = lowStockThreshold,
        unit = unit,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}

@Entity(tableName = "movements")
data class StockMovementEntity(
    @PrimaryKey val id: String,
    val partId: String,
    val partName: String,
    val type: String,
    val quantityDelta: Long,
    val unitPrice: Long,
    val totalAmount: Long,
    val note: String,
    val createdAt: Long,
    val unit: String = ProductUnit.PIECE.code,
) {
    fun toModel(): StockMovement = StockMovement(
        id = id,
        partId = partId,
        partName = partName,
        type = type,
        quantityDelta = quantityDelta,
        unitPrice = unitPrice,
        totalAmount = totalAmount,
        note = note,
        unit = unit,
        createdAt = createdAt,
    )
}

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val amount: Long,
    val note: String,
    val createdAt: Long,
) {
    fun toModel(): Expense = Expense(
        id = id,
        title = title,
        category = category,
        amount = amount,
        note = note,
        createdAt = createdAt,
    )
}

@Dao
interface SparePartDao {
    @Query("SELECT * FROM parts ORDER BY LOWER(name) ASC")
    fun observeAllParts(): Flow<List<SparePartEntity>>

    @Query("SELECT * FROM parts ORDER BY LOWER(name) ASC")
    suspend fun getAllPartsOnce(): List<SparePartEntity>

    @Query("SELECT * FROM parts WHERE id = :id LIMIT 1")
    suspend fun getPartById(id: String): SparePartEntity?

    @Query("SELECT COUNT(*) FROM parts")
    suspend fun countParts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPart(part: SparePartEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllParts(parts: List<SparePartEntity>)

    @Update
    suspend fun updatePart(part: SparePartEntity)

    @Query("UPDATE parts SET quantity = quantity + :delta, updatedAt = :updatedAt WHERE id = :id")
    suspend fun incrementStock(id: String, delta: Long, updatedAt: Long)

    @Query("DELETE FROM parts WHERE id = :id")
    suspend fun deletePartById(id: String)

    @Query("DELETE FROM parts")
    suspend fun clearAllParts()
}

@Dao
interface StockMovementDao {
    @Query("SELECT * FROM movements ORDER BY createdAt DESC LIMIT 300")
    fun observeRecentMovements(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM movements ORDER BY createdAt DESC")
    suspend fun getAllMovementsOnce(): List<StockMovementEntity>

    @Query("SELECT * FROM movements WHERE id = :id LIMIT 1")
    suspend fun getMovementById(id: String): StockMovementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovement(movement: StockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMovements(movements: List<StockMovementEntity>)

    @Query("DELETE FROM movements WHERE id = :id")
    suspend fun deleteMovementById(id: String)

    @Query("DELETE FROM movements")
    suspend fun clearAllMovements()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    suspend fun getAllExpensesOnce(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllExpenses(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: String)

    @Query("DELETE FROM expenses")
    suspend fun clearAllExpenses()
}

@Database(
    entities = [
        SparePartEntity::class,
        StockMovementEntity::class,
        ExpenseEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sparePartDao(): SparePartDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun expenseDao(): ExpenseDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE parts ADD COLUMN unit TEXT NOT NULL DEFAULT 'isa'")
                db.execSQL("ALTER TABLE movements ADD COLUMN unit TEXT NOT NULL DEFAULT 'isa'")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tahiry_stock_offline.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
