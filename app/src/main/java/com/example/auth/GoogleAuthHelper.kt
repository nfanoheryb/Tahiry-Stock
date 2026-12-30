package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import java.security.MessageDigest
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.ui.theme.LocalWorkshopColors
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(currentUser)
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Suppress("DEPRECATION")
fun getInstalledApkSha1(context: Context): String {
    return runCatching {
        val pm = context.packageManager
        val pkgName = context.packageName
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            if (signingInfo == null) null
            else if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
            else signingInfo.signingCertificateHistory
        } else {
            pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES).signatures
        }
        val bytes = certs?.firstOrNull()?.toByteArray() ?: return@runCatching "UNKNOWN"
        val digest = MessageDigest.getInstance("SHA-1").digest(bytes)
        digest.joinToString(":") { "%02X".format(it) }
    }.getOrElse { "ERR" }
}

private const val EXPECTED_DEBUG_SHA1 = "F1:C6:4D:54:BA:36:C6:A4:8F:83:65:65:1C:35:BB:51:C0:E3:45:E6"

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
): Job? {
    if (runCatching { Firebase.auth.currentUser }.getOrNull() != null) {
        onAuthSuccess()
        return null
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return null
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

private suspend fun exchangeGoogleCredential(
    credential: androidx.credentials.Credential,
): Result<Unit> {
    return if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        runCatching {
            val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
            Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
            Unit
        }
    } else {
        Result.failure(IllegalStateException("Karazana kaonty tsy fantatra."))
    }
}

private fun formatDiagnosticError(context: Context, rawDetail: String): String {
    val sha1 = getInstalledApkSha1(context)
    val shaStatus = if (sha1.equals(EXPECTED_DEBUG_SHA1, ignoreCase = true)) {
        "SHA-1 OK (${sha1.take(11)}...)"
    } else {
        "SHA-1 DISO: ${sha1.take(17)}... (tokony ${EXPECTED_DEBUG_SHA1.take(11)}...)"
    }
    return "Nikatona ny Google Sign-In: $rawDetail\n$shaStatus"
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Tsy hita ny sehatra fanokafana Google Sign-In.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Tsy ampy ny fikirakirana default_web_client_id.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, primaryRequest).credential
            exchangeGoogleCredential(cred)
                .onSuccess { onAuthSuccess() }
                .onFailure { err ->
                    onAuthError("Tsy nahomby Firebase Auth: ${err.localizedMessage ?: err.javaClass.simpleName}")
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Primary Google Sign-In failed (${e.javaClass.simpleName}): ${e.message}", e)
            // Fallback 1: GetGoogleIdOption with filterByAuthorizedAccounts = false (more reliable on MIUI/HyperOS)
            try {
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setAutoSelectEnabled(false)
                    .setServerClientId(clientId)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                val cred = credentialManager.getCredential(activity, fallbackRequest).credential
                exchangeGoogleCredential(cred)
                    .onSuccess { onAuthSuccess() }
                    .onFailure { err ->
                        onAuthError("Tsy nahomby Firebase Auth: ${err.localizedMessage ?: err.javaClass.simpleName}")
                    }
            } catch (fe: CancellationException) {
                throw fe
            } catch (fe: Exception) {
                Log.w("Auth", "Fallback Google Sign-In failed (${fe.javaClass.simpleName}): ${fe.message}", fe)
                val combined = "${e.message.orEmpty()} ${fe.message.orEmpty()}"
                val isCredentialCacheIssue = combined.contains("28433") ||
                    combined.contains("NoCredential", ignoreCase = true) ||
                    combined.contains("Cannot find a matching credential", ignoreCase = true) ||
                    combined.contains("one tap", ignoreCase = true) ||
                    fe is GetCredentialCancellationException ||
                    e is GetCredentialCancellationException
                if (isCredentialCacheIssue) {
                    // Fallback 2: launch Firebase Chrome OAuth automatically (bypasses broken One Tap / 28433 cache)
                    try {
                        delay(250L)
                        val provider = OAuthProvider.newBuilder("google.com")
                            .setScopes(listOf("email", "profile"))
                            .addCustomParameter("prompt", "select_account")
                            .build()
                        val auth = Firebase.auth
                        val pending = auth.pendingAuthResult
                        val result = if (pending != null) {
                            pending.await()
                        } else {
                            auth.startActivityForSignInWithProvider(activity, provider).await()
                        }
                        if (result.user != null) {
                            onAuthSuccess()
                        } else {
                            onAuthCancelled()
                            onAuthError("Tsy nisy kaonty Gmail tafaverina avy amin'ny Chrome.")
                        }
                    } catch (be: CancellationException) {
                        throw be
                    } catch (be: Exception) {
                        Log.w("Auth", "Auto Chrome OAuth fallback failed: ${be.message}", be)
                        onAuthCancelled()
                        val codePart = (be as? FirebaseAuthException)?.errorCode?.let { "[$it] " }.orEmpty()
                        val chromeDetail = if (be is FirebaseAuthException && be.errorCode == "ERROR_OPERATION_NOT_ALLOWED") {
                            "Tsy mbola velona ao amin'ny Firebase Console ny Google Sign-In."
                        } else {
                            be.localizedMessage ?: be.javaClass.simpleName
                        }
                        onAuthError(formatDiagnosticError(context, "Chrome OAuth: $codePart$chromeDetail"))
                    }
                } else {
                    val friendly = when {
                        combined.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                            combined.contains("10:") ->
                            "Diso ny fanamarinana SHA-1 amin'ny Google Sign-In."
                        else -> fe.localizedMessage ?: e.localizedMessage ?: fe.javaClass.simpleName
                    }
                    onAuthError(formatDiagnosticError(context, friendly))
                }
            }
        }
    }
}

fun onGoogleBrowserSignInClicked(
    context: Context,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Tsy hita ny sehatra fanokafana Chrome.")
        return
    }
    val provider = OAuthProvider.newBuilder("google.com")
        .setScopes(listOf("email", "profile"))
        .addCustomParameter("prompt", "select_account")
        .build()

    scope.launch {
        try {
            val auth = Firebase.auth
            val pending = auth.pendingAuthResult
            val result = if (pending != null) {
                pending.await()
            } else {
                auth.startActivityForSignInWithProvider(activity, provider).await()
            }
            if (result.user != null) {
                onAuthSuccess()
            } else {
                onAuthError("Tsy nisy kaonty Gmail tafaverina avy amin'ny navigateur.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Browser Google Sign-In failed", e)
            val codePart = (e as? FirebaseAuthException)?.errorCode?.let { "[$it] " }.orEmpty()
            val detail = if (e is FirebaseAuthException && e.errorCode == "ERROR_OPERATION_NOT_ALLOWED") {
                "Tsy mbola velona ao amin'ny Firebase Console ny Google Sign-In."
            } else {
                e.localizedMessage ?: e.javaClass.simpleName
            }
            onAuthError(formatDiagnosticError(context, "Chrome Gmail: $codePart$detail"))
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    beforeSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                beforeSignOut()
            } catch (e: Exception) {
                Log.w("Auth", "Pre-signout cleanup warning: ${e.message}")
            }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    revokedMessage: String?,
    onDismissRevokedMessage: () -> Unit,
    onAuthSuccess: () -> Unit,
    onContinueOffline: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    val workshop = LocalWorkshopColors.current

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var autoSignInJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(Unit) {
        // Complete any pending Chrome OAuth sign-in result after process recreation
        runCatching {
            Firebase.auth.pendingAuthResult
                ?.addOnSuccessListener { res ->
                    if (res.user != null) onAuthSuccess()
                }
                ?.addOnFailureListener { err ->
                    val codePart = (err as? FirebaseAuthException)?.errorCode?.let { "[$it] " }.orEmpty()
                    errorMessage = formatDiagnosticError(
                        context,
                        "Chrome Gmail: $codePart${err.localizedMessage ?: err.javaClass.simpleName}",
                    )
                }
        }
        if (revokedMessage == null && credentialManager != null) {
            autoSignInJob = attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(workshop.heroStart, workshop.heroEnd, MaterialTheme.colorScheme.background)
                )
            )
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_workshop_banner),
                contentDescription = "Tahiry Stock",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(24.dp)),
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Tahiry Stock",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Fitantanana entana (Épicerie, kojakoja, fivarotana), varotra harona, fandaniana ary printsy Bluetooth 57mm.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FeatureBullet(
                        icon = Icons.Outlined.Devices,
                        text = "Kaonty Gmail 1 = finday 3 (raha faha-4 dia mikatona ny voalohany)",
                    )
                    FeatureBullet(
                        icon = Icons.Outlined.CloudSync,
                        text = "Mandeha Offline, voatahiry ho azy ao amin'ny Gmail rehefa misy connexion",
                    )
                    FeatureBullet(
                        icon = Icons.Outlined.QrCodeScanner,
                        text = "QR Scanner varotra + printsy 57mm Bluetooth + lisansa",
                    )

                    if (!revokedMessage.isNullOrBlank()) {
                        Surface(
                            color = workshop.dangerContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = revokedMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = workshop.danger,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    errorMessage?.let { err ->
                        Surface(
                            color = workshop.dangerContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = workshop.danger,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Button(
                        enabled = !isLoading,
                        onClick = {
                            autoSignInJob?.cancel()
                            autoSignInJob = null
                            onDismissRevokedMessage()
                            errorMessage = null
                            val cm = credentialManager
                            if (cm == null) {
                                errorMessage = "Tsy misy Google Credential Manager. Ampiasao 'Miditra amin'ny Chrome'."
                                return@Button
                            }
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = cm,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = { isLoading = false },
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button"),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Outlined.Login, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Miditra amin'ny Gmail (Google)",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }

                    androidx.compose.material3.OutlinedButton(
                        enabled = !isLoading,
                        onClick = {
                            autoSignInJob?.cancel()
                            autoSignInJob = null
                            onDismissRevokedMessage()
                            errorMessage = null
                            isLoading = true
                            onGoogleBrowserSignInClicked(
                                context = context,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("google_browser_sign_in_button"),
                    ) {
                        Text(
                            text = "Miditra Gmail amin'ny Chrome",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    androidx.compose.material3.TextButton(
                        enabled = !isLoading,
                        onClick = onContinueOffline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("continue_offline_button"),
                    ) {
                        Text(
                            text = "Hanohy Offline (an-finday aloha)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureBullet(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
