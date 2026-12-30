package com.example.data

import com.example.model.Expense
import com.example.model.SparePart
import com.example.model.StockMovement
import org.json.JSONArray
import org.json.JSONObject

data class FullBackupBundle(
    val shopName: String,
    val phone: String,
    val address: String,
    val parts: List<SparePart>,
    val movements: List<StockMovement>,
    val expenses: List<Expense>,
)

object BackupManager {

    fun encodeToJson(
        settings: ShopSettings,
        parts: List<SparePart>,
        movements: List<StockMovement>,
        expenses: List<Expense>,
    ): String {
        val root = JSONObject().apply {
            put("version", 2)
            put("exportedAt", System.currentTimeMillis())
            put("shop", JSONObject().apply {
                put("shopName", settings.shopName)
                put("phone", settings.phone)
                put("address", settings.address)
            })
            put("parts", JSONArray().apply {
                parts.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("refCode", p.refCode)
                        put("name", p.name)
                        put("category", p.category)
                        put("quantity", p.quantity)
                        put("purchasePrice", p.purchasePrice)
                        put("sellingPrice", p.sellingPrice)
                        put("lowStockThreshold", p.lowStockThreshold)
                        put("unit", p.displayUnit)
                        put("createdAt", p.createdAt)
                        put("updatedAt", p.updatedAt)
                    })
                }
            })
            put("movements", JSONArray().apply {
                movements.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("partId", m.partId)
                        put("partName", m.partName)
                        put("type", m.type)
                        put("quantityDelta", m.quantityDelta)
                        put("unitPrice", m.unitPrice)
                        put("totalAmount", m.totalAmount)
                        put("note", m.note)
                        put("unit", m.displayUnit)
                        put("createdAt", m.createdAt)
                    })
                }
            })
            put("expenses", JSONArray().apply {
                expenses.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("title", e.title)
                        put("category", e.category)
                        put("amount", e.amount)
                        put("note", e.note)
                        put("createdAt", e.createdAt)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun decodeFromJson(rawJson: String): Result<FullBackupBundle> {
        return runCatching {
            val root = JSONObject(rawJson)
            val shopObj = root.optJSONObject("shop")
            val shopName = shopObj?.optString("shopName", "").orEmpty()
            val phone = shopObj?.optString("phone", "").orEmpty()
            val address = shopObj?.optString("address", "").orEmpty()

            val parts = mutableListOf<SparePart>()
            val partsArr = root.optJSONArray("parts")
            if (partsArr != null) {
                for (i in 0 until partsArr.length()) {
                    val o = partsArr.optJSONObject(i) ?: continue
                    val name = o.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    parts.add(
                        SparePart(
                            id = o.optString("id", "part_${System.currentTimeMillis()}_$i"),
                            refCode = o.optString("refCode", ""),
                            name = name.take(120),
                            category = o.optString("category", "Other Parts").take(50),
                            quantity = o.optLong("quantity", 0L).coerceIn(-100000L, 10000000L),
                            purchasePrice = o.optLong("purchasePrice", 0L).coerceIn(0L, 1000000000L),
                            sellingPrice = o.optLong("sellingPrice", 0L).coerceIn(0L, 1000000000L),
                            lowStockThreshold = o.optLong("lowStockThreshold", 5L).coerceIn(0L, 10000L),
                            unit = o.optString("unit", "isa").trim().take(20).ifBlank { "isa" },
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                        )
                    )
                }
            }

            val movements = mutableListOf<StockMovement>()
            val movArr = root.optJSONArray("movements")
            if (movArr != null) {
                for (i in 0 until movArr.length()) {
                    val o = movArr.optJSONObject(i) ?: continue
                    val partName = o.optString("partName", "").trim()
                    if (partName.isEmpty()) continue
                    movements.add(
                        StockMovement(
                            id = o.optString("id", "mov_${System.currentTimeMillis()}_$i"),
                            partId = o.optString("partId", ""),
                            partName = partName.take(120),
                            type = o.optString("type", "SALE"),
                            quantityDelta = o.optLong("quantityDelta", 0L),
                            unitPrice = o.optLong("unitPrice", 0L),
                            totalAmount = o.optLong("totalAmount", 0L),
                            note = o.optString("note", "").take(200),
                            unit = o.optString("unit", "isa").trim().take(20).ifBlank { "isa" },
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        )
                    )
                }
            }

            val expenses = mutableListOf<Expense>()
            val expArr = root.optJSONArray("expenses")
            if (expArr != null) {
                for (i in 0 until expArr.length()) {
                    val o = expArr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "").trim()
                    if (title.isEmpty()) continue
                    expenses.add(
                        Expense(
                            id = o.optString("id", "exp_${System.currentTimeMillis()}_$i"),
                            title = title.take(120),
                            category = o.optString("category", "Hafa").take(50),
                            amount = o.optLong("amount", 0L).coerceIn(0L, 1000000000L),
                            note = o.optString("note", "").take(200),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        )
                    )
                }
            }

            require(parts.isNotEmpty() || movements.isNotEmpty() || expenses.isNotEmpty()) {
                "Tsy misy angona hita ao amin'ity rakitra backup ity."
            }
            FullBackupBundle(shopName, phone, address, parts, movements, expenses)
        }
    }
}
