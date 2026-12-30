package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.ui.formatAriary
import com.example.ui.formatTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.Normalizer
import java.util.UUID

data class PairedPrinter(
    val name: String,
    val address: String,
)

data class ReceiptLineItem(
    val name: String,
    val quantity: Long,
    val unitPrice: Long,
    val unit: String = "isa",
) {
    val lineTotal: Long get() = quantity * unitPrice
}

data class SaleReceipt(
    val receiptId: String,
    val createdAtMillis: Long,
    val items: List<ReceiptLineItem>,
    val note: String = "",
) {
    val totalAmount: Long get() = items.sumOf { it.lineTotal }
}

object BluetoothPrinterHelper {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private const val LINE_WIDTH = 32 // 57mm / 58mm thermal paper width

    fun hasBluetoothPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun listPairedPrinters(context: Context): Result<List<PairedPrinter>> {
        return runCatching {
            if (!hasBluetoothPermission(context)) {
                error("Mila omena alalana Bluetooth aloha.")
            }
            val adapter = getBluetoothAdapter(context)
                ?: error("Tsy misy Bluetooth ity finday ity.")
            if (!adapter.isEnabled) {
                error("Sokafy aloha ny Bluetooth ao amin'ny finday.")
            }
            adapter.bondedDevices.orEmpty().map { device: BluetoothDevice ->
                PairedPrinter(
                    name = device.name?.takeIf { it.isNotBlank() } ?: "Printsy (${device.address})",
                    address = device.address,
                )
            }.sortedBy { it.name.lowercase() }
        }
    }

    fun formatReceiptText(settings: ShopSettings, receipt: SaleReceipt): String {
        val sb = StringBuilder()
        val sep = "-".repeat(LINE_WIDTH)
        sb.appendLine(centerText(toAscii(settings.shopName.ifBlank { "Tahiry Stock" })))
        if (settings.address.isNotBlank()) {
            sb.appendLine(centerText(toAscii(settings.address)))
        }
        if (settings.phone.isNotBlank()) {
            sb.appendLine(centerText("Tel: ${toAscii(settings.phone)}"))
        }
        sb.appendLine(sep)
        sb.appendLine("Daty: ${formatTimestamp(receipt.createdAtMillis)}")
        sb.appendLine("Resia: ${receipt.receiptId.takeLast(8).uppercase()}")
        if (receipt.note.isNotBlank()) {
            sb.appendLine("Fanam.: ${toAscii(receipt.note)}")
        }
        sb.appendLine(sep)
        for (item in receipt.items) {
            sb.appendLine(toAscii(item.name).take(LINE_WIDTH))
            val unitSuffix = item.unit.trim().takeIf { it.isNotBlank() && it != "isa" }?.let { " $it" }.orEmpty()
            val left = " ${item.quantity}$unitSuffix x ${formatAriary(item.unitPrice)}"
            val right = formatAriary(item.lineTotal)
            sb.appendLine(alignLeftRight(left, right))
        }
        sb.appendLine(sep)
        sb.appendLine(alignLeftRight("TOTALY", formatAriary(receipt.totalAmount)))
        sb.appendLine(sep)
        sb.appendLine(centerText("Misaotra indrindra!"))
        sb.appendLine(centerText("Tahiry Stock"))
        return sb.toString()
    }

    @SuppressLint("MissingPermission")
    suspend fun printReceipt57mm(
        context: Context,
        printerAddress: String,
        settings: ShopSettings,
        receipt: SaleReceipt,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasBluetoothPermission(context)) {
                error("Mila omena alalana Bluetooth aloha.")
            }
            if (printerAddress.isBlank()) {
                error("Mifidiana printsy Bluetooth ao amin'ny Parametres aloha.")
            }
            val adapter = getBluetoothAdapter(context)
                ?: error("Tsy misy Bluetooth ity finday ity.")
            if (!adapter.isEnabled) {
                error("Sokafy aloha ny Bluetooth.")
            }
            val device = adapter.getRemoteDevice(printerAddress)
            adapter.cancelDiscovery()
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.use { s ->
                s.connect()
                val out = s.outputStream
                out.write(buildEscPosBytes(settings, receipt))
                out.flush()
            }
        }
    }

    private fun buildEscPosBytes(settings: ShopSettings, receipt: SaleReceipt): ByteArray {
        val bos = ByteArrayOutputStream()
        // Initialize printer
        bos.write(byteArrayOf(0x1B, 0x40))
        // Center align + Bold Double height for shop name
        bos.write(byteArrayOf(0x1B, 0x61, 0x01))
        bos.write(byteArrayOf(0x1B, 0x45, 0x01))
        bos.write((toAscii(settings.shopName.ifBlank { "Tahiry Stock" }) + "\n").toByteArray(Charsets.US_ASCII))
        bos.write(byteArrayOf(0x1B, 0x45, 0x00))

        if (settings.address.isNotBlank()) {
            bos.write((toAscii(settings.address) + "\n").toByteArray(Charsets.US_ASCII))
        }
        if (settings.phone.isNotBlank()) {
            bos.write(("Tel: ${toAscii(settings.phone)}\n").toByteArray(Charsets.US_ASCII))
        }

        // Left align body
        bos.write(byteArrayOf(0x1B, 0x61, 0x00))
        val sep = "-".repeat(LINE_WIDTH) + "\n"
        bos.write(sep.toByteArray(Charsets.US_ASCII))
        bos.write(("Daty: ${formatTimestamp(receipt.createdAtMillis)}\n").toByteArray(Charsets.US_ASCII))
        bos.write(("Resia: ${receipt.receiptId.takeLast(8).uppercase()}\n").toByteArray(Charsets.US_ASCII))
        if (receipt.note.isNotBlank()) {
            bos.write(("Fanam.: ${toAscii(receipt.note)}\n").toByteArray(Charsets.US_ASCII))
        }
        bos.write(sep.toByteArray(Charsets.US_ASCII))

        for (item in receipt.items) {
            bos.write((toAscii(item.name).take(LINE_WIDTH) + "\n").toByteArray(Charsets.US_ASCII))
            val unitSuffix = item.unit.trim().takeIf { it.isNotBlank() && it != "isa" }?.let { " $it" }.orEmpty()
            val left = " ${item.quantity}$unitSuffix x ${formatAriary(item.unitPrice)}"
            val right = formatAriary(item.lineTotal)
            bos.write((alignLeftRight(left, right) + "\n").toByteArray(Charsets.US_ASCII))
        }

        bos.write(sep.toByteArray(Charsets.US_ASCII))
        // Bold total
        bos.write(byteArrayOf(0x1B, 0x45, 0x01))
        bos.write((alignLeftRight("TOTALY", formatAriary(receipt.totalAmount)) + "\n").toByteArray(Charsets.US_ASCII))
        bos.write(byteArrayOf(0x1B, 0x45, 0x00))
        bos.write(sep.toByteArray(Charsets.US_ASCII))

        // Center footer + feed lines
        bos.write(byteArrayOf(0x1B, 0x61, 0x01))
        bos.write("Misaotra indrindra!\n".toByteArray(Charsets.US_ASCII))
        bos.write("Tahiry Stock\n\n\n\n".toByteArray(Charsets.US_ASCII))
        // Partial cut (ignored gracefully by printers without cutter)
        bos.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        return bos.toByteArray()
    }

    private fun getBluetoothAdapter(context: Context): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    private fun centerText(text: String): String {
        if (text.length >= LINE_WIDTH) return text.take(LINE_WIDTH)
        val pad = (LINE_WIDTH - text.length) / 2
        return " ".repeat(pad) + text
    }

    private fun alignLeftRight(left: String, right: String): String {
        val space = LINE_WIDTH - left.length - right.length
        return if (space >= 1) {
            left + " ".repeat(space) + right
        } else {
            val truncatedLeft = left.take((LINE_WIDTH - right.length - 1).coerceAtLeast(1))
            "$truncatedLeft $right"
        }
    }

    private fun toAscii(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return normalized.replace(Regex("[^\\x20-\\x7E]"), "")
    }
}
