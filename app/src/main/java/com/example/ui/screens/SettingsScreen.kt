package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BluetoothPrinterHelper
import com.example.data.CloudSyncManager
import com.example.data.DeviceSessionInfo
import com.example.data.LicenseManager
import com.example.data.LicensePlan
import com.example.data.PairedPrinter
import com.example.data.ShareLinkHelper
import com.example.data.ShopSettings
import com.example.ui.components.QrScannerDialog
import com.example.ui.formatTimestamp
import com.example.ui.theme.LocalWorkshopColors
import com.example.ui.theme.MonoSmallStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userEmail: String,
    displayName: String,
    settings: ShopSettings,
    activeDevices: List<DeviceSessionInfo>,
    isOnline: Boolean,
    isSyncing: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSyncNow: () -> Unit,
    onSaveShopInfo: (shopName: String, phone: String, address: String) -> Unit,
    onSelectPrinter: (name: String, address: String) -> Unit,
    onActivateLicense: (code: String) -> Result<String>,
    onExportBackupJson: suspend () -> String,
    onRestoreBackupJson: (json: String, replaceAll: Boolean) -> Unit,
    onDeleteCloudData: (alsoClearLocal: Boolean) -> Unit,
    onSignOut: () -> Unit,
    onSaveApkUrl: (String) -> Unit = {},
    isSignedIn: Boolean = true,
    onSignInClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val workshop = LocalWorkshopColors.current

    // Editable shop fields
    var shopName by remember(settings.shopName) { mutableStateOf(settings.shopName) }
    var phone by remember(settings.phone) { mutableStateOf(settings.phone) }
    var address by remember(settings.address) { mutableStateOf(settings.address) }

    // Bluetooth printer state
    var pairedPrinters by remember { mutableStateOf<List<PairedPrinter>>(emptyList()) }
    var printerStatus by remember { mutableStateOf<String?>(null) }

    fun loadPrinters() {
        BluetoothPrinterHelper.listPairedPrinters(context)
            .onSuccess { list ->
                pairedPrinters = list
                printerStatus = if (list.isEmpty()) {
                    "Tsy misy printsy Bluetooth mifandray (paired) ao amin'ny finday."
                } else {
                    "Printsy hita: ${list.size}"
                }
            }
            .onFailure { err ->
                printerStatus = err.localizedMessage ?: "Tsy afaka namaky Bluetooth."
            }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            loadPrinters()
        } else {
            printerStatus = "Mila alalana Bluetooth vao afaka misafidy printsy."
        }
    }

    // SAF Backup Export / Import
    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onExportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Tsy afaka nanoratra ilay rakitra.")
                    }
                }.onSuccess {
                    Toast.makeText(context, "Voatahiry ny rakitra backup!", Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Tsy nahomby ny backup.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: error("Tsy afaka namaky ilay rakitra.")
                    }
                }.onSuccess { json ->
                    pendingRestoreJson = json
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Tsy nahomby ny famakiana.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // APK download QR state
    var apkUrlInput by remember(settings.apkDownloadUrl) { mutableStateOf(settings.apkDownloadUrl) }
    val apkQrBitmap = remember(apkUrlInput) {
        val trimmed = apkUrlInput.trim()
        if (trimmed.isNotBlank()) ShareLinkHelper.generateQrBitmap(trimmed, sizePx = 520) else null
    }

    // License & Code Generator state
    var licenseInput by remember { mutableStateOf("") }
    var licenseStatus by remember { mutableStateOf<String?>(null) }
    var licenseError by remember { mutableStateOf(false) }
    var showLicenseQrScanner by remember { mutableStateOf(false) }

    var genPlan by remember { mutableStateOf(LicensePlan.DAYS_30) }
    var genTargetCode by remember { mutableStateOf("") }
    var generatedCode by remember { mutableStateOf("") }
    val generatedQrBitmap = remember(generatedCode) {
        if (generatedCode.isNotBlank()) ShareLinkHelper.generateQrBitmap(generatedCode, sizePx = 420) else null
    }

    // Danger Zone Delete Gmail Cloud Data Dialog
    var showDeleteCloudDialog by remember { mutableStateOf(false) }
    var alsoClearLocalOnDelete by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Hiverina",
                        )
                    }
                    Text(
                        text = "Paramètres",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 1. Gmail Account & 3-Device Session Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (isOnline) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = if (isOnline) workshop.healthy else workshop.warning,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName.ifBlank { "Kaonty Gmail" },
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = userEmail.ifBlank { "Miditra Gmail" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                color = if (isOnline) workshop.healthyContainer else workshop.warningContainer,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = if (isOnline) "ONLINE" else "OFFLINE",
                                    style = MonoSmallStyle,
                                    color = if (isOnline) workshop.healthy else workshop.warning,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        if (settings.lastSyncAtMillis > 0L) {
                            Text(
                                text = "Sync farany: ${formatTimestamp(settings.lastSyncAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        HorizontalDivider()

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Devices,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Finday mifandray (${activeDevices.size}/${CloudSyncManager.MAX_ACTIVE_DEVICES})",
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Text(
                            text = "Kaonty Gmail iray dia finday 3 ihany. Raha misy faha-4 miditra dia mikatona ho azy ny voalohany.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (activeDevices.isEmpty()) {
                            Text(
                                text = "• ${settings.deviceName} (ity finday ity)",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        } else {
                            activeDevices.forEach { dev ->
                                val isThisDevice = dev.deviceId == settings.deviceId
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isThisDevice) "• ${dev.deviceName} (ity)" else "• ${dev.deviceName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isThisDevice) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (dev.loginAtMillis > 0L) {
                                        Text(
                                            text = formatTimestamp(dev.loginAtMillis),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (isSignedIn) {
                                Button(
                                    enabled = !isSyncing,
                                    onClick = onSyncNow,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_sync_now_button"),
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sync Gmail", maxLines = 1)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_sign_out_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Hivoaka", maxLines = 1)
                                }
                            } else {
                                Button(
                                    onClick = onSignInClick,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_sign_in_button"),
                                ) {
                                    Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Miditra amin'ny Gmail (Google)", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Shop Info Card (Name, Phone, Address)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Store, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Mombamomba ny Fivarotana", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = shopName,
                            onValueChange = { shopName = it },
                            label = { Text("Anaran'ny fivarotana") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_shop_name_input"),
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Laharana finday") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_phone_input"),
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Adiresy") },
                            singleLine = false,
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("settings_address_input"),
                        )
                        Button(
                            onClick = { onSaveShopInfo(shopName, phone, address) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_save_shop_button"),
                        ) {
                            Text("Tehirizo ny mombamomba")
                        }
                    }
                }
            }

            // 3. Bluetooth 57mm Printer Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Print, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Printsy Bluetooth 57mm", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = if (settings.printerName.isNotBlank()) {
                                "Voafidy: ${settings.printerName} (${settings.printerAddress})"
                            } else {
                                "Tsy mbola misy printsy voafidy."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                    !BluetoothPrinterHelper.hasBluetoothPermission(context)
                                ) {
                                    btPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.BLUETOOTH_CONNECT,
                                            Manifest.permission.BLUETOOTH_SCAN,
                                        )
                                    )
                                } else {
                                    loadPrinters()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_scan_printers_button"),
                        ) {
                            Text("Hitady printsy Bluetooth mifandray")
                        }
                        printerStatus?.let { status ->
                            Text(
                                text = status,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        pairedPrinters.forEach { printer ->
                            val selected = printer.address == settings.printerAddress
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectPrinter(printer.name, printer.address) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(printer.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(printer.address, style = MonoSmallStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (selected) {
                                        Icon(
                                            Icons.Outlined.CheckCircle,
                                            contentDescription = "Voafidy",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Backup & Restore Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Fitahirizana & Famerenana (Backup)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Tehirizo ho rakitra JSON ao anaty finday na Google Drive ny tahiry, varotra ary fandaniana rehetra.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    createBackupLauncher.launch("tahiry_stock_backup_${System.currentTimeMillis() / 1000}.json")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_backup_export_button"),
                            ) {
                                Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tehirizo", maxLines = 1)
                            }
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = {
                                    openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_backup_restore_button"),
                            ) {
                                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Avereno", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 4b. APK Download QR Code Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("QR Code hakana APK", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Ataovy scan amin'ny finday hafa ity QR Code ity mba hakana ny APK Tahiry Stock.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (apkQrBitmap != null) {
                            Image(
                                bitmap = apkQrBitmap.asImageBitmap(),
                                contentDescription = "QR Code hakana APK Tahiry Stock",
                                modifier = Modifier
                                    .size(200.dp)
                                    .background(Color.White, RoundedCornerShape(14.dp))
                                    .padding(10.dp),
                            )
                        }
                        OutlinedTextField(
                            value = apkUrlInput,
                            onValueChange = { apkUrlInput = it },
                            label = { Text("Rohy (URL) hakana APK") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_apk_url_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { onSaveApkUrl(apkUrlInput) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_save_apk_url_button"),
                            ) {
                                Text("Tehirizo rohy", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val link = apkUrlInput.trim()
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("APK Tahiry Stock", link))
                                    Toast.makeText(context, "Voadika ny rohy APK!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Adikao rohy", modifier = Modifier.size(18.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    val link = apkUrlInput.trim()
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Alaivo eto ny APK Tahiry Stock: $link")
                                    }
                                    context.startActivity(Intent.createChooser(share, "Hizara rohy APK"))
                                },
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = "Hizara rohy", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // 5. License Activation & Code Generator Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Verified,
                                contentDescription = null,
                                tint = if (settings.isLicenseActive) workshop.healthy else workshop.danger,
                            )
                            Text("Lisansa", style = MaterialTheme.typography.titleMedium)
                        }

                        Surface(
                            color = if (settings.isLicenseActive) workshop.healthyContainer else workshop.dangerContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Sata: ${settings.licensePlan.labelMg}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (settings.isLicenseActive) workshop.healthy else workshop.danger,
                                )
                                Text(
                                    text = if (settings.licensePlan == LicensePlan.LIFETIME) {
                                        "Mandrakizay (tsy tapitra)"
                                    } else if (settings.isLicenseActive) {
                                        "Andro sisa: ${settings.remainingDays} andro"
                                    } else {
                                        "Tapitra ny lisansa. Ampidiro kaody vaovao."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = "Kaodin'ity finday ity: ${settings.shortShopCode}",
                                    style = MonoSmallStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = licenseInput,
                                onValueChange = { licenseInput = it.uppercase() },
                                label = { Text("Kaody lisansa (TS-...)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("settings_license_input"),
                            )
                            IconButton(
                                onClick = { showLicenseQrScanner = true },
                                modifier = Modifier.testTag("settings_scan_license_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCodeScanner,
                                    contentDescription = "Scan QR lisansa",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Button(
                            onClick = {
                                val res = onActivateLicense(licenseInput)
                                res.onSuccess { msg ->
                                    licenseError = false
                                    licenseStatus = msg
                                    licenseInput = ""
                                }.onFailure { err ->
                                    licenseError = true
                                    licenseStatus = err.localizedMessage ?: "Kaody tsy mety."
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_activate_license_button"),
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Hamarino Lisansa")
                        }
                        licenseStatus?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (licenseError) workshop.danger else workshop.healthy,
                            )
                        }

                        if (isSignedIn && LicenseManager.isOwnerEmail(userEmail)) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                            Text(
                                text = "Mamorona Kaody Lisansa (Tompony)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    LicensePlan.DAYS_7 to "7 Andro",
                                    LicensePlan.DAYS_30 to "30 Andro",
                                    LicensePlan.DAYS_90 to "90 Andro",
                                    LicensePlan.DAYS_180 to "6 Volana",
                                    LicensePlan.YEAR_1 to "1 Taona",
                                    LicensePlan.LIFETIME to "Mandrakizay",
                                ).forEach { (plan, label) ->
                                    FilterChip(
                                        selected = genPlan == plan,
                                        onClick = { genPlan = plan },
                                        label = { Text(label, maxLines = 1) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = genTargetCode,
                                onValueChange = { genTargetCode = it.uppercase() },
                                label = { Text("Kaody finday lasibatra (foana = ALL)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("settings_gen_target_input"),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = genTargetCode.equals(settings.shortShopCode, ignoreCase = true),
                                    onClick = { genTargetCode = settings.shortShopCode },
                                    label = { Text("Ity finday (${settings.shortShopCode})") },
                                )
                                FilterChip(
                                    selected = genTargetCode.isBlank() || genTargetCode.equals("ALL", ignoreCase = true),
                                    onClick = { genTargetCode = "" },
                                    label = { Text("ALL (Rehetra)") },
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    generatedCode = LicenseManager.generateCode(genPlan, genTargetCode)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_generate_code_button"),
                            ) {
                                Text("Mamorona Kaody (${genPlan.labelMg})")
                            }
                            if (generatedCode.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = generatedCode,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                        if (generatedQrBitmap != null) {
                                            Image(
                                                bitmap = generatedQrBitmap.asImageBitmap(),
                                                contentDescription = "QR Code kaody lisansa",
                                                modifier = Modifier
                                                    .size(140.dp)
                                                    .background(Color.White, RoundedCornerShape(10.dp))
                                                    .padding(6.dp),
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("Kaody Lisansa", generatedCode))
                                                Toast.makeText(context, "Voadika ilay kaody!", Toast.LENGTH_SHORT).show()
                                            }) {
                                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Adikao")
                                            }
                                            TextButton(onClick = {
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, "Kaody lisansa Tahiry Stock (${genPlan.labelMg}): $generatedCode")
                                                }
                                                context.startActivity(Intent.createChooser(share, "Hizara kaody"))
                                            }) {
                                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Hizara")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Danger Zone — Delete Gmail Cloud Data
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = workshop.dangerContainer.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = workshop.danger)
                            Text(
                                text = "Faritra Mailo",
                                style = MaterialTheme.typography.titleMedium,
                                color = workshop.danger,
                            )
                        }
                        Text(
                            text = if (isSignedIn) {
                                "Mamafa ny tahiry rehetra voatahiry ao anaty kaonty Gmail (kojakoja, varotra, fandaniana)."
                            } else {
                                "Mila miditra Gmail aloha vao afaka mamafa ny tahiry anaty Gmail."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            enabled = !isBusy && isSignedIn,
                            onClick = {
                                alsoClearLocalOnDelete = false
                                showDeleteCloudDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = workshop.danger,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_delete_cloud_button"),
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Hamafa tahiry anaty Gmail")
                        }
                    }
                }
            }
        }
    }

    pendingRestoreJson?.let { rawJson ->
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            icon = { Icon(Icons.Outlined.Restore, contentDescription = null) },
            title = { Text("Hamerina rakitra backup?") },
            text = {
                Text("Fidio raha ampidirina manampy ny tahiry efa misy sa soloina daholo.")
            },
            confirmButton = {
                Button(onClick = {
                    onRestoreBackupJson(rawJson, false)
                    pendingRestoreJson = null
                }) {
                    Text("Ampiana")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { pendingRestoreJson = null }) {
                        Text("Aoka ihany")
                    }
                    TextButton(onClick = {
                        onRestoreBackupJson(rawJson, true)
                        pendingRestoreJson = null
                    }) {
                        Text("Soloina daholo", color = workshop.danger)
                    }
                }
            },
        )
    }

    if (showDeleteCloudDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteCloudDialog = false },
            icon = { Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = workshop.danger) },
            title = { Text("Hamafa tahiry anaty Gmail?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ho voafafa ny kojakoja, varotra ary fandaniana rehetra ao amin'ny kaontinao Gmail.")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { alsoClearLocalOnDelete = !alsoClearLocalOnDelete },
                    ) {
                        Checkbox(
                            checked = alsoClearLocalOnDelete,
                            onCheckedChange = { alsoClearLocalOnDelete = it },
                        )
                        Text(
                            text = "Fafana koa ny ao anaty finday (Offline)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = workshop.danger,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    onClick = {
                        onDeleteCloudData(alsoClearLocalOnDelete)
                        showDeleteCloudDialog = false
                    },
                ) {
                    Text("Hamafa")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteCloudDialog = false }) {
                    Text("Aoka ihany")
                }
            },
        )
    }

    if (showLicenseQrScanner) {
        QrScannerDialog(
            title = "Scan QR Kaody Lisansa",
            onCodeScanned = { scanned ->
                licenseInput = scanned.trim().uppercase()
                showLicenseQrScanner = false
            },
            onDismiss = { showLicenseQrScanner = false },
        )
    }
}
