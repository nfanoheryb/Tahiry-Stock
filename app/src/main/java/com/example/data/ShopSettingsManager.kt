package com.example.data

import android.content.Context
import android.os.Build
import com.example.model.ShopType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class LicensePlan(val code: String, val labelMg: String, val durationDays: Int) {
    TRIAL("TRIAL", "Andrana (7 andro)", 7),
    DAYS_7("7D", "7 Andro (1 Herinandro)", 7),
    DAYS_30("30D", "1 Volana (30 andro)", 30),
    DAYS_90("90D", "3 Volana (90 andro)", 90),
    DAYS_180("180D", "6 Volana (180 andro)", 180),
    YEAR_1("1Y", "1 Taona (365 andro)", 365),
    LIFETIME("LIFE", "Mandrakizay (Lifetime)", 36500);

    companion object {
        fun fromName(raw: String): LicensePlan =
            entries.firstOrNull { it.name == raw || it.code == raw } ?: TRIAL
    }
}

data class ShopSettings(
    val shopName: String = "Tahiry Stock",
    val phone: String = "",
    val address: String = "",
    val printerName: String = "",
    val printerAddress: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val licenseCode: String = "",
    val licensePlan: LicensePlan = LicensePlan.TRIAL,
    val licenseExpiryMillis: Long = 0L,
    val lastSyncAtMillis: Long = 0L,
    val apkDownloadUrl: String = ShopSettingsManager.DEFAULT_APK_DOWNLOAD_URL,
    val shopType: ShopType = ShopType.GENERAL,
) {
    val isLicenseActive: Boolean
        get() = licensePlan == LicensePlan.LIFETIME || licenseExpiryMillis > System.currentTimeMillis()

    val remainingDays: Long
        get() {
            if (licensePlan == LicensePlan.LIFETIME) return 9999L
            val diff = licenseExpiryMillis - System.currentTimeMillis()
            if (diff <= 0L) return 0L
            return (diff / (24L * 60L * 60L * 1000L)) + 1L
        }

    val shortShopCode: String
        get() = deviceId.filter { it.isLetterOrDigit() }.take(6).uppercase().ifBlank { "TS0001" }
}

class ShopSettingsManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadOrInit())
    val settings: StateFlow<ShopSettings> = _settings.asStateFlow()

    private fun loadOrInit(): ShopSettings {
        var deviceId = prefs.getString(KEY_DEVICE_ID, null)
        if (deviceId.isNullOrBlank()) {
            deviceId = "dev_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            prefs.edit().putString(KEY_DEVICE_ID, deviceId).apply()
        }

        val defaultDeviceName = buildString {
            val brand = Build.MANUFACTURER?.trim().orEmpty()
            val model = Build.MODEL?.trim().orEmpty()
            if (brand.isNotBlank()) append(brand.replaceFirstChar { it.uppercase() }).append(" ")
            append(model.ifBlank { "Finday Android" })
        }.take(100)

        var expiry = prefs.getLong(KEY_LICENSE_EXPIRY, 0L)
        if (expiry <= 0L) {
            expiry = System.currentTimeMillis() + (7L * 24L * 60L * 60L * 1000L)
            prefs.edit().putLong(KEY_LICENSE_EXPIRY, expiry).apply()
        }

        return ShopSettings(
            shopName = prefs.getString(KEY_SHOP_NAME, "Tahiry Stock") ?: "Tahiry Stock",
            phone = prefs.getString(KEY_PHONE, "") ?: "",
            address = prefs.getString(KEY_ADDRESS, "") ?: "",
            printerName = prefs.getString(KEY_PRINTER_NAME, "") ?: "",
            printerAddress = prefs.getString(KEY_PRINTER_ADDRESS, "") ?: "",
            deviceId = deviceId,
            deviceName = prefs.getString(KEY_DEVICE_NAME, defaultDeviceName) ?: defaultDeviceName,
            licenseCode = prefs.getString(KEY_LICENSE_CODE, "") ?: "",
            licensePlan = LicensePlan.fromName(prefs.getString(KEY_LICENSE_PLAN, LicensePlan.TRIAL.name) ?: LicensePlan.TRIAL.name),
            licenseExpiryMillis = expiry,
            lastSyncAtMillis = prefs.getLong(KEY_LAST_SYNC, 0L),
            apkDownloadUrl = prefs.getString(KEY_APK_URL, DEFAULT_APK_DOWNLOAD_URL)
                ?.trim()
                ?.takeIf { it.isNotBlank() && it != LEGACY_ACTIONS_URL }
                ?: DEFAULT_APK_DOWNLOAD_URL,
            shopType = ShopType.fromName(prefs.getString(KEY_SHOP_TYPE, ShopType.GENERAL.name) ?: ShopType.GENERAL.name),
        )
    }

    fun updateShopInfo(shopName: String, phone: String, address: String) {
        val cleanName = shopName.trim().ifBlank { "Tahiry Stock" }.take(80)
        val cleanPhone = phone.trim().take(40)
        val cleanAddress = address.trim().take(160)
        prefs.edit()
            .putString(KEY_SHOP_NAME, cleanName)
            .putString(KEY_PHONE, cleanPhone)
            .putString(KEY_ADDRESS, cleanAddress)
            .apply()
        _settings.value = _settings.value.copy(
            shopName = cleanName,
            phone = cleanPhone,
            address = cleanAddress,
        )
    }

    fun updatePrinter(name: String, address: String) {
        prefs.edit()
            .putString(KEY_PRINTER_NAME, name)
            .putString(KEY_PRINTER_ADDRESS, address)
            .apply()
        _settings.value = _settings.value.copy(
            printerName = name,
            printerAddress = address,
        )
    }

    fun updateLicense(code: String, plan: LicensePlan, expiryMillis: Long) {
        prefs.edit()
            .putString(KEY_LICENSE_CODE, code)
            .putString(KEY_LICENSE_PLAN, plan.name)
            .putLong(KEY_LICENSE_EXPIRY, expiryMillis)
            .apply()
        _settings.value = _settings.value.copy(
            licenseCode = code,
            licensePlan = plan,
            licenseExpiryMillis = expiryMillis,
        )
    }

    fun updateLastSync(timestampMillis: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC, timestampMillis).apply()
        _settings.value = _settings.value.copy(lastSyncAtMillis = timestampMillis)
    }

    fun updateApkDownloadUrl(url: String) {
        val cleanUrl = url.trim().ifBlank { DEFAULT_APK_DOWNLOAD_URL }.take(300)
        prefs.edit().putString(KEY_APK_URL, cleanUrl).apply()
        _settings.value = _settings.value.copy(apkDownloadUrl = cleanUrl)
    }

    fun updateShopType(shopType: ShopType) {
        prefs.edit().putString(KEY_SHOP_TYPE, shopType.name).apply()
        _settings.value = _settings.value.copy(shopType = shopType)
    }

    fun getLastSignedInUid(): String =
        prefs.getString(KEY_LAST_SIGNIN_UID, "") ?: ""

    fun setLastSignedInUid(uid: String) {
        prefs.edit().putString(KEY_LAST_SIGNIN_UID, uid).apply()
    }

    companion object {
        const val DEFAULT_APK_DOWNLOAD_URL = "https://github.com/nfanoheryb/Tahiry-Stock/releases/latest/download/Tahiry-Stock.apk"
        private const val LEGACY_ACTIONS_URL = "https://github.com/nfanoheryb/Tahiry-Stock/actions"
        private const val PREFS_NAME = "tahiry_stock_settings_v1"
        private const val KEY_SHOP_NAME = "shop_name"
        private const val KEY_PHONE = "phone"
        private const val KEY_ADDRESS = "address"
        private const val KEY_PRINTER_NAME = "printer_name"
        private const val KEY_PRINTER_ADDRESS = "printer_address"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_DEVICE_NAME = "device_name"
        private const val KEY_LICENSE_CODE = "license_code"
        private const val KEY_LICENSE_PLAN = "license_plan"
        private const val KEY_LICENSE_EXPIRY = "license_expiry"
        private const val KEY_LAST_SYNC = "last_sync"
        private const val KEY_APK_URL = "apk_download_url"
        private const val KEY_LAST_SIGNIN_UID = "last_signin_uid"
        private const val KEY_SHOP_TYPE = "shop_type"
    }
}
