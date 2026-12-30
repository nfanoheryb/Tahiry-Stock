package com.example.data

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.util.Base64
import com.example.model.Expense
import com.example.model.ExpenseCategory
import com.example.model.SparePart
import com.example.model.classifyPartCategory
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class ShareBundlePayload(
    val parts: List<ParsedCsvPart>,
    val expenses: List<ImportedExpense>,
)

data class ImportedExpense(
    val title: String,
    val category: String,
    val amount: Long,
    val note: String,
    val createdAt: Long,
)

object ShareLinkHelper {

    const val SCHEME = "tahirystock"
    const val HOST = "import"
    const val MAX_QR_CHARS = 2200

    /**
     * Builds a compressed deep link (`tahirystock://import?d=...`) containing spare parts and expenses.
     */
    fun buildShareLink(parts: List<SparePart>, expenses: List<Expense>): String {
        val json = JSONObject().apply {
            put("v", 1)
            put("p", JSONArray().apply {
                for (part in parts) {
                    put(JSONArray().apply {
                        put(part.refCode)
                        put(part.name)
                        put(part.quantity)
                        put(part.purchasePrice)
                        put(part.sellingPrice)
                        put(part.category)
                    })
                }
            })
            put("e", JSONArray().apply {
                for (exp in expenses) {
                    put(JSONArray().apply {
                        put(exp.title)
                        put(exp.category)
                        put(exp.amount)
                        put(exp.note)
                        put(exp.createdAt)
                    })
                }
            })
        }
        val compressed = gzipCompress(json.toString().toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(compressed, Base64.URL_SAFE or Base64.NO_WRAP)
        return "$SCHEME://$HOST?d=$encoded"
    }

    /**
     * Builds a compact share link containing a single spare part.
     */
    fun buildSinglePartLink(part: SparePart): String {
        return buildShareLink(parts = listOf(part), expenses = emptyList())
    }

    /**
     * Builds a compact QR payload when the full catalog link exceeds single-QR density limits.
     */
    fun buildSummaryQrPayload(parts: List<SparePart>, expenses: List<Expense>): String {
        val totalCost = parts.sumOf { it.totalCostValue }
        val totalRetail = parts.sumOf { it.totalRetailValue }
        val totalExpenses = expenses.sumOf { it.amount }
        return buildString {
            appendLine("TAHIRY STOCK")
            appendLine("Karazana: ${parts.size}")
            appendLine("Sandan'ny tahiry: $totalCost Ar")
            appendLine("Sandan'ny varotra: $totalRetail Ar")
            appendLine("Fandaniana: $totalExpenses Ar")
            appendLine("Tombony vinavinaina: ${totalRetail - totalCost} Ar")
            append("Ampiasao ny rohy 'Hizara Rohy' mba hampidirana ny tahiry manontolo.")
        }
    }

    /**
     * Parses a `tahirystock://import?d=...` link (or raw encoded payload string) into parts and expenses.
     */
    fun parseShareLinkOrCode(rawInput: String): Result<ShareBundlePayload> {
        return runCatching {
            val trimmed = rawInput.trim()
            require(trimmed.isNotEmpty()) { "Tsy misy rohy na kaody nampidirina." }

            val encodedData = when {
                trimmed.startsWith("$SCHEME://", ignoreCase = true) -> {
                    val uri = Uri.parse(trimmed)
                    uri.getQueryParameter("d")
                        ?: error("Tsy feno ny rohy fizarana.")
                }
                trimmed.contains("d=") -> {
                    trimmed.substringAfter("d=").substringBefore("&").trim()
                }
                else -> trimmed
            }

            val compressedBytes = Base64.decode(encodedData, Base64.URL_SAFE or Base64.NO_WRAP)
            val jsonStr = gzipDecompress(compressedBytes).toString(Charsets.UTF_8)
            val root = JSONObject(jsonStr)

            val partsList = mutableListOf<ParsedCsvPart>()
            val partsArr = root.optJSONArray("p")
            if (partsArr != null) {
                for (i in 0 until partsArr.length()) {
                    val row = partsArr.optJSONArray(i) ?: continue
                    val ref = row.optString(0, "").trim().take(40)
                    val name = row.optString(1, "").trim().take(120)
                    if (name.isEmpty()) continue
                    val qty = row.optLong(2, 0L).coerceIn(-100000L, 10000000L)
                    val buy = row.optLong(3, 0L).coerceIn(0L, 1000000000L)
                    val sell = row.optLong(4, 0L).coerceIn(0L, 1000000000L)
                    partsList.add(
                        ParsedCsvPart(
                            refCode = ref,
                            name = name,
                            quantity = qty,
                            purchasePrice = buy,
                            sellingPrice = sell,
                        )
                    )
                }
            }

            val expList = mutableListOf<ImportedExpense>()
            val expArr = root.optJSONArray("e")
            if (expArr != null) {
                for (i in 0 until expArr.length()) {
                    val row = expArr.optJSONArray(i) ?: continue
                    val title = row.optString(0, "").trim().take(120)
                    if (title.isEmpty()) continue
                    val cat = row.optString(1, ExpenseCategory.OTHER.label).trim().take(50)
                    val amount = row.optLong(2, 0L).coerceIn(0L, 1000000000L)
                    val note = row.optString(3, "").trim().take(200)
                    val createdAt = row.optLong(4, System.currentTimeMillis())
                    expList.add(
                        ImportedExpense(
                            title = title,
                            category = cat.ifBlank { ExpenseCategory.OTHER.label },
                            amount = amount,
                            note = note,
                            createdAt = createdAt,
                        )
                    )
                }
            }

            require(partsList.isNotEmpty() || expList.isNotEmpty()) {
                "Tsy misy kojakoja na fandaniana hita tao anatin'ny rohy."
            }
            ShareBundlePayload(parts = partsList, expenses = expList)
        }
    }

    /**
     * Generates an offline QR Code Bitmap using ZXing Core.
     */
    fun generateQrBitmap(content: String, sizePx: Int = 720): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 1,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
            )
            val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            val darkColor = Color.rgb(0x18, 0x1C, 0x22)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix.get(x, y)) darkColor else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun generatePartShareQrText(part: SparePart): String {
        val link = buildSinglePartLink(part)
        return if (link.length <= MAX_QR_CHARS) {
            link
        } else {
            "${part.name} | n°${part.refCode} | Stock: ${part.quantity} | Varotra: ${part.sellingPrice} Ar"
        }
    }

    fun resolveCategory(name: String): String = classifyPartCategory(name).label

    private fun gzipCompress(bytes: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(bytes) }
        return bos.toByteArray()
    }

    private fun gzipDecompress(bytes: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(bytes)).use { gis ->
            gis.copyTo(bos)
        }
        return bos.toByteArray()
    }
}
