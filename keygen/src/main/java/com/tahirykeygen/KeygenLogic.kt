package com.tahirykeygen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

enum class KeygenPlan(
    val code: String,
    val shortLabel: String,
    val labelMg: String,
    val durationDays: Int,
) {
    DAYS_7("7D", "7 Andro", "7 Andro (1 Herinandro)", 7),
    DAYS_30("30D", "30 Andro", "1 Volana (30 andro)", 30),
    DAYS_90("90D", "90 Andro", "3 Volana (90 andro)", 90),
    DAYS_180("180D", "6 Volana", "6 Volana (180 andro)", 180),
    YEAR_1("1Y", "1 Taona", "1 Taona (365 andro)", 365),
    LIFETIME("LIFE", "Mandrakizay", "Mandrakizay (Lifetime)", 36500);

    companion object {
        fun fromCode(raw: String): KeygenPlan =
            entries.firstOrNull { it.code == raw } ?: DAYS_30
    }
}

data class GeneratedKeyEntry(
    val id: String,
    val code: String,
    val planCode: String,
    val targetCode: String,
    val clientNote: String,
    val createdAtMillis: Long,
) {
    val plan: KeygenPlan get() = KeygenPlan.fromCode(planCode)
}

object KeygenLogic {
    private const val SIGNATURE_NAMESPACE = "TAHIRY-STOCK-LICENSE-SIGN-V1"

    fun normalizeTarget(raw: String): String {
        val cleaned = raw.trim().uppercase().filter { it.isLetterOrDigit() }.take(8)
        return cleaned.ifBlank { "ALL" }
    }

    /**
     * Generates a signed Tahiry Stock license code compatible with LicenseManager.validateCode().
     * Format: TS-{7D|30D|90D|180D|1Y|LIFE}-{TARGET|ALL}-{SHA256[:8]}
     */
    fun generateCode(plan: KeygenPlan, targetCode: String = ""): String {
        val normalizedTarget = normalizeTarget(targetCode)
        val sig = computeSignature(plan.code, normalizedTarget)
        return "TS-${plan.code}-$normalizedTarget-$sig"
    }

    private fun computeSignature(planCode: String, targetCode: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$SIGNATURE_NAMESPACE|$planCode|$targetCode".toByteArray(Charsets.UTF_8))
        return digest.take(4).joinToString("") { "%02X".format(it) }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()
    }
}

class KeygenHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<GeneratedKeyEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        GeneratedKeyEntry(
                            id = obj.optString("id"),
                            code = obj.optString("code"),
                            planCode = obj.optString("planCode", "30D"),
                            targetCode = obj.optString("targetCode", "ALL"),
                            clientNote = obj.optString("clientNote", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", 0L),
                        )
                    )
                }
            }.filter { it.code.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun saveEntry(entry: GeneratedKeyEntry): List<GeneratedKeyEntry> {
        val updated = (listOf(entry) + loadAll().filterNot { it.id == entry.id }).take(MAX_HISTORY)
        persist(updated)
        return updated
    }

    fun deleteEntry(id: String): List<GeneratedKeyEntry> {
        val updated = loadAll().filterNot { it.id == id }
        persist(updated)
        return updated
    }

    fun clearAll(): List<GeneratedKeyEntry> {
        prefs.edit().remove(KEY_HISTORY).apply()
        return emptyList()
    }

    private fun persist(items: List<GeneratedKeyEntry>) {
        val array = JSONArray()
        for (item in items) {
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("code", item.code)
                    put("planCode", item.planCode)
                    put("targetCode", item.targetCode)
                    put("clientNote", item.clientNote)
                    put("createdAtMillis", item.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "tahiry_keygen_history_v1"
        const val KEY_HISTORY = "entries_json"
        const val MAX_HISTORY = 100
    }
}
