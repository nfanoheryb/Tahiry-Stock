package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.R
import com.example.model.Expense
import com.example.model.SparePart
import com.example.model.StockMovement
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class DeviceSessionInfo(
    val deviceId: String,
    val deviceName: String,
    val active: Boolean,
    val loginAtMillis: Long,
    val lastSeenAtMillis: Long,
)

class CloudSyncManager(
    context: Context,
    private val settingsManager: ShopSettingsManager,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) {
    private val appContext = context.applicationContext

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Mila miditra Gmail aloha.")
    }

    fun isOnline(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun observeNetworkAvailable(): Flow<Boolean> = callbackFlow {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(false)
            close()
            return@callbackFlow
        }
        trySend(isOnline())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(isOnline())
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val registered = try {
            cm.registerNetworkCallback(request, callback)
            true
        } catch (_: Exception) {
            false
        }
        awaitClose {
            if (registered) {
                try {
                    cm.unregisterNetworkCallback(callback)
                } catch (_: Exception) {
                }
            }
        }
    }

    /**
     * Registers this device session under /users/{uid}/devices/{deviceId} and enforces
     * a strict FIFO limit of 3 active devices (if a 4th device joins, the oldest is deactivated).
     */
    suspend fun registerDeviceAndEnforceLimit(uid: String): Result<Int> {
        val settings = settingsManager.settings.value
        val devicesCol = db.collection("users").document(uid).collection("devices")
        val myDoc = devicesCol.document(settings.deviceId)
        return try {
            val payload = mapOf(
                "userId" to uid,
                "deviceName" to settings.deviceName.take(100).ifBlank { "Finday Android" },
                "active" to true,
                "loginAt" to FieldValue.serverTimestamp(),
                "lastSeenAt" to FieldValue.serverTimestamp(),
            )
            myDoc.set(payload).await()

            val snap = devicesCol.get().await()
            val activeDevices = snap.documents
                .filter { it.getBoolean("active") == true }
                .sortedBy { doc ->
                    val ts = doc.getTimestamp("loginAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (doc.id == settings.deviceId) Long.MAX_VALUE else (ts?.toDate()?.time ?: 0L)
                }

            var evicted = 0
            if (activeDevices.size > MAX_ACTIVE_DEVICES) {
                val excessCount = activeDevices.size - MAX_ACTIVE_DEVICES
                val toEvict = activeDevices.take(excessCount)
                for (oldDoc in toEvict) {
                    if (oldDoc.id == settings.deviceId) continue
                    devicesCol.document(oldDoc.id).update(
                        mapOf(
                            "active" to false,
                            "lastSeenAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    evicted++
                }
            }
            Result.success(evicted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, myDoc.path)
            Result.failure(e)
        }
    }

    suspend fun deactivateCurrentDevice(uid: String): Result<Unit> {
        val deviceId = settingsManager.settings.value.deviceId
        val docRef = db.collection("users").document(uid).collection("devices").document(deviceId)
        return try {
            docRef.update(
                mapOf(
                    "active" to false,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Emits true only if THIS device session was confirmed active on the server during this
     * login session and was later deactivated (e.g. a 4th device evicted it).
     * This prevents stale active=false state from previous sign-outs from kicking the user out.
     */
    fun observeCurrentDeviceRevoked(uid: String): Flow<Boolean> = flow {
        val deviceId = settingsManager.settings.value.deviceId
        val docRef = db.collection("users").document(uid).collection("devices").document(deviceId)
        var confirmedActive = false
        docRef.snapshots()
            .map { snapshot ->
                val active = snapshot.exists() && snapshot.getBoolean("active") == true
                val isFromServer = !snapshot.metadata.isFromCache
                if (active && isFromServer) {
                    confirmedActive = true
                    false
                } else if (confirmedActive && isFromServer && snapshot.exists() && snapshot.getBoolean("active") == false) {
                    true
                } else {
                    false
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, docRef.path)
                }
                emit(false)
            }
            .collect { revoked -> emit(revoked) }
    }

    fun observeActiveDevices(uid: String): Flow<List<DeviceSessionInfo>> = flow {
        val col = db.collection("users").document(uid).collection("devices")
        col.snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    val active = doc.getBoolean("active") ?: false
                    if (!active) return@mapNotNull null
                    val loginAt = doc.getTimestamp("loginAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: 0L
                    val lastSeen = doc.getTimestamp("lastSeenAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: loginAt
                    DeviceSessionInfo(
                        deviceId = doc.id,
                        deviceName = doc.getString("deviceName") ?: "Finday Android",
                        active = true,
                        loginAtMillis = loginAt,
                        lastSeenAtMillis = lastSeen,
                    )
                }.sortedByDescending { it.loginAtMillis }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, col.path)
                }
                emit(emptyList())
            }
            .collect { emit(it) }
    }

    suspend fun syncShopProfile(displayName: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val settings = settingsManager.settings.value
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(100),
                    "shopName" to settings.shopName.take(80).ifBlank { "Tahiry Stock" },
                    "phone" to settings.phone.take(40),
                    "address" to settings.address.take(160),
                    "catalogSeeded" to true,
                    "licenseCode" to settings.licenseCode.take(80),
                    "licensePlan" to settings.licensePlan.name,
                    "licenseExpiryMillis" to maxOf(0L, settings.licenseExpiryMillis),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to displayName.take(100),
                    "shopName" to settings.shopName.take(80).ifBlank { "Tahiry Stock" },
                    "phone" to settings.phone.take(40),
                    "address" to settings.address.take(160),
                    "catalogSeeded" to true,
                    "licenseCode" to settings.licenseCode.take(80),
                    "licensePlan" to settings.licensePlan.name,
                    "licenseExpiryMillis" to maxOf(0L, settings.licenseExpiryMillis),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Pushes all local Room records up to Firestore in chunks of 400.
     */
    suspend fun pushAllToCloud(
        parts: List<SparePart>,
        movements: List<StockMovement>,
        expenses: List<Expense>,
        displayName: String,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val userDoc = db.collection("users").document(uid)
        return try {
            syncShopProfile(displayName)

            val partsCol = userDoc.collection("parts")
            parts.chunked(BATCH_SIZE).forEach { chunk ->
                val batch = db.batch()
                for (part in chunk) {
                    val docId = sanitizeDocId(part.id)
                    val payload = mapOf(
                        "userId" to uid,
                        "refCode" to part.refCode.take(40),
                        "name" to part.name.take(120).ifBlank { "Kojakoja" },
                        "category" to part.category.take(50).ifBlank { "Other Parts" },
                        "quantity" to part.quantity.coerceIn(-100000L, 10000000L),
                        "purchasePrice" to part.purchasePrice.coerceIn(0L, 1000000000L),
                        "sellingPrice" to part.sellingPrice.coerceIn(0L, 1000000000L),
                        "lowStockThreshold" to part.lowStockThreshold.coerceIn(0L, 10000L),
                        "unit" to part.displayUnit.take(20),
                        "createdAt" to safePastTimestamp(part.createdAt),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(partsCol.document(docId), payload, SetOptions.merge())
                }
                batch.commit().await()
            }

            val movCol = userDoc.collection("movements")
            movements.take(MAX_SYNC_MOVEMENTS).chunked(BATCH_SIZE).forEach { chunk ->
                val batch = db.batch()
                for (mov in chunk) {
                    val docId = sanitizeDocId(mov.id)
                    val safeDelta = if (mov.quantityDelta == 0L) 1L else mov.quantityDelta.coerceIn(-1000000L, 1000000L)
                    val payload = mapOf(
                        "userId" to uid,
                        "partId" to sanitizeDocId(mov.partId),
                        "partName" to mov.partName.take(120).ifBlank { "Entana" },
                        "type" to mov.movementType.name,
                        "quantityDelta" to safeDelta,
                        "unitPrice" to mov.unitPrice.coerceIn(0L, 1000000000L),
                        "totalAmount" to mov.totalAmount.coerceIn(0L, 100000000000L),
                        "note" to mov.note.take(200),
                        "unit" to mov.displayUnit.take(20),
                        "createdAt" to safePastTimestamp(mov.createdAt),
                    )
                    batch.set(movCol.document(docId), payload)
                }
                batch.commit().await()
            }

            val expCol = userDoc.collection("expenses")
            expenses.chunked(BATCH_SIZE).forEach { chunk ->
                val batch = db.batch()
                for (exp in chunk) {
                    val docId = sanitizeDocId(exp.id)
                    val payload = mapOf(
                        "userId" to uid,
                        "title" to exp.title.take(120).ifBlank { "Fandaniana" },
                        "category" to exp.category.take(50).ifBlank { "Hafa" },
                        "amount" to exp.amount.coerceIn(0L, 1000000000L),
                        "note" to exp.note.take(200),
                        "createdAt" to safePastTimestamp(exp.createdAt),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(expCol.document(docId), payload, SetOptions.merge())
                }
                batch.commit().await()
            }

            settingsManager.updateLastSync(System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDoc.path)
            Result.failure(e)
        }
    }

    /**
     * Pulls all cloud records from Firestore for restoration/sync onto a device.
     */
    suspend fun pullAllFromCloud(): Result<CloudSnapshotData> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val userDoc = db.collection("users").document(uid)
        return try {
            val profileSnap = userDoc.get().await()
            if (profileSnap.exists()) {
                val cloudShop = profileSnap.getString("shopName").orEmpty()
                val cloudPhone = profileSnap.getString("phone").orEmpty()
                val cloudAddress = profileSnap.getString("address").orEmpty()
                if (cloudShop.isNotBlank()) {
                    settingsManager.updateShopInfo(cloudShop, cloudPhone, cloudAddress)
                }
                val cloudPlan = profileSnap.getString("licensePlan")
                val cloudCode = profileSnap.getString("licenseCode").orEmpty()
                val cloudExpiry = (profileSnap.get("licenseExpiryMillis") as? Number)?.toLong() ?: 0L
                if (!cloudPlan.isNullOrBlank() && cloudExpiry > settingsManager.settings.value.licenseExpiryMillis) {
                    settingsManager.updateLicense(cloudCode, LicensePlan.fromName(cloudPlan), cloudExpiry)
                }
            }

            val partsSnap = userDoc.collection("parts").get().await()
            val parts = partsSnap.documents.map { doc ->
                SparePart(
                    id = doc.id,
                    refCode = doc.getString("refCode").orEmpty(),
                    name = doc.getString("name").orEmpty(),
                    category = doc.getString("category") ?: "Other Parts",
                    quantity = (doc.get("quantity") as? Number)?.toLong() ?: 0L,
                    purchasePrice = (doc.get("purchasePrice") as? Number)?.toLong() ?: 0L,
                    sellingPrice = (doc.get("sellingPrice") as? Number)?.toLong() ?: 0L,
                    lowStockThreshold = (doc.get("lowStockThreshold") as? Number)?.toLong() ?: 5L,
                    unit = doc.getString("unit")?.takeIf { it.isNotBlank() } ?: "isa",
                    createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: System.currentTimeMillis(),
                )
            }.filter { it.name.isNotBlank() }

            val movSnap = userDoc.collection("movements").get().await()
            val movements = movSnap.documents.map { doc ->
                StockMovement(
                    id = doc.id,
                    partId = doc.getString("partId").orEmpty(),
                    partName = doc.getString("partName").orEmpty(),
                    type = doc.getString("type") ?: "SALE",
                    quantityDelta = (doc.get("quantityDelta") as? Number)?.toLong() ?: 0L,
                    unitPrice = (doc.get("unitPrice") as? Number)?.toLong() ?: 0L,
                    totalAmount = (doc.get("totalAmount") as? Number)?.toLong() ?: 0L,
                    note = doc.getString("note").orEmpty(),
                    unit = doc.getString("unit")?.takeIf { it.isNotBlank() } ?: "isa",
                    createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: System.currentTimeMillis(),
                )
            }.filter { it.partName.isNotBlank() }

            val expSnap = userDoc.collection("expenses").get().await()
            val expenses = expSnap.documents.map { doc ->
                Expense(
                    id = doc.id,
                    title = doc.getString("title").orEmpty(),
                    category = doc.getString("category") ?: "Hafa",
                    amount = (doc.get("amount") as? Number)?.toLong() ?: 0L,
                    note = doc.getString("note").orEmpty(),
                    createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: System.currentTimeMillis(),
                )
            }.filter { it.title.isNotBlank() }

            settingsManager.updateLastSync(System.currentTimeMillis())
            Result.success(CloudSnapshotData(parts, movements, expenses))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, userDoc.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMovementInCloud(movementId: String, restoredPart: SparePart?): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val userDoc = db.collection("users").document(uid)
        val movDoc = userDoc.collection("movements").document(sanitizeDocId(movementId))
        return try {
            // Delete movement independently so a missing/unsynced part doc never rolls back deletion.
            movDoc.delete().await()
            if (restoredPart != null) {
                runCatching {
                    userDoc.collection("parts").document(sanitizeDocId(restoredPart.id))
                        .update(
                            mapOf(
                                "quantity" to restoredPart.quantity.coerceIn(-100000L, 10000000L),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, movDoc.path)
            Result.failure(e)
        }
    }

    suspend fun deletePartInCloud(partId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("parts").document(sanitizeDocId(partId))
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpenseInCloud(expenseId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("expenses").document(sanitizeDocId(expenseId))
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Deletes all synced shop data (parts, movements, expenses) in the user's Gmail Firestore account.
     */
    suspend fun deleteAllCloudData(): Result<Int> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val userDoc = db.collection("users").document(uid)
        return try {
            var deletedCount = 0
            for (subName in listOf("parts", "movements", "expenses")) {
                val col = userDoc.collection(subName)
                val snap = col.get().await()
                snap.documents.chunked(BATCH_SIZE).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                    deletedCount += chunk.size
                }
            }
            if (userDoc.get().await().exists()) {
                userDoc.update(
                    mapOf(
                        "catalogSeeded" to false,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(deletedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userDoc.path)
            Result.failure(e)
        }
    }

    private fun safePastTimestamp(epochMillis: Long): Timestamp {
        val safeMillis = minOf(epochMillis, System.currentTimeMillis() - 1000L).coerceAtLeast(1L)
        return Timestamp(java.util.Date(safeMillis))
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }
    }

    companion object {
        const val MAX_ACTIVE_DEVICES = 3
        private const val BATCH_SIZE = 350
        private const val MAX_SYNC_MOVEMENTS = 300
    }
}

data class CloudSnapshotData(
    val parts: List<SparePart>,
    val movements: List<StockMovement>,
    val expenses: List<Expense>,
)
