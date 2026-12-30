package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.CloudSyncManager
import com.example.data.InventoryRepository
import com.example.data.ShareLinkHelper
import com.example.data.ShopSettingsManager
import com.example.model.UiState
import com.example.ui.components.QrShareDialog
import com.example.ui.components.ReceiptPrintDialog
import com.example.ui.components.ShareLinkImportDialog
import com.example.ui.screens.CounterScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.TahiryStockTheme
import com.example.viewmodel.InventoryViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

const val ROUTE_OVERVIEW = "overview"
const val ROUTE_INVENTORY = "inventory"
const val ROUTE_COUNTER = "counter"
const val ROUTE_EXPENSES = "expenses"
const val ROUTE_LEDGER = "ledger"
const val ROUTE_SETTINGS = "settings"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val Destinations = listOf(
    NavDestination(
        route = ROUTE_OVERVIEW,
        labelRes = R.string.nav_overview,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_overview",
    ),
    NavDestination(
        route = ROUTE_INVENTORY,
        labelRes = R.string.nav_inventory,
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_inventory",
    ),
    NavDestination(
        route = ROUTE_COUNTER,
        labelRes = R.string.nav_counter,
        selectedIcon = Icons.Filled.PointOfSale,
        unselectedIcon = Icons.Outlined.PointOfSale,
        testTag = "nav_counter",
    ),
    NavDestination(
        route = ROUTE_EXPENSES,
        labelRes = R.string.nav_expenses,
        selectedIcon = Icons.Filled.Payments,
        unselectedIcon = Icons.Outlined.Payments,
        testTag = "nav_expenses",
    ),
    NavDestination(
        route = ROUTE_LEDGER,
        labelRes = R.string.nav_ledger,
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_ledger",
    ),
)

class MainActivity : ComponentActivity() {
    private val incomingShareLink = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            TahiryStockTheme {
                val authInstance = remember { runCatching { Firebase.auth }.getOrNull() }
                val userFlow = remember(authInstance) {
                    authInstance?.authStateFlow() ?: MutableStateFlow(null)
                }
                val user by userFlow.collectAsStateWithLifecycle(initialValue = authInstance?.currentUser)
                var revokedMessage by remember { mutableStateOf<String?>(null) }
                var continueOffline by remember { mutableStateOf(false) }

                val currentUser = user
                if (currentUser == null && !continueOffline) {
                    AuthScreen(
                        revokedMessage = revokedMessage,
                        onDismissRevokedMessage = { revokedMessage = null },
                        onAuthSuccess = {
                            revokedMessage = null
                            continueOffline = false
                        },
                        onContinueOffline = {
                            revokedMessage = null
                            continueOffline = true
                        },
                    )
                } else {
                    val shellKey = currentUser?.uid ?: "offline_local"
                    key(shellKey) {
                        AuthenticatedTahiryShell(
                            user = currentUser,
                            incomingShareLinkFlow = incomingShareLink,
                            onConsumeIncomingLink = { incomingShareLink.value = null },
                            onRequestSignIn = { continueOffline = false },
                            onDeviceRevoked = {
                                continueOffline = false
                                revokedMessage = "Nikatona ity finday ity satria nisy finday faha-4 niditra taminao Gmail."
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme.equals(ShareLinkHelper.SCHEME, ignoreCase = true) &&
            data.host.equals(ShareLinkHelper.HOST, ignoreCase = true)
        ) {
            incomingShareLink.value = data.toString()
        }
    }
}

@Composable
private fun AuthenticatedTahiryShell(
    user: FirebaseUser?,
    incomingShareLinkFlow: MutableStateFlow<String?>,
    onConsumeIncomingLink: () -> Unit,
    onRequestSignIn: () -> Unit,
    onDeviceRevoked: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }

    val viewModel: InventoryViewModel = viewModel(
        key = user?.uid ?: "offline_local",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val settingsManager = ShopSettingsManager(app.applicationContext)
                val cloudSyncManager = if (user != null) {
                    runCatching { CloudSyncManager(app.applicationContext, settingsManager) }.getOrNull()
                } else {
                    null
                }
                InventoryViewModel(
                    repository = InventoryRepository(app.applicationContext),
                    settingsManager = settingsManager,
                    cloudSyncManager = cloudSyncManager,
                    currentUserId = user?.uid,
                    displayName = user?.displayName ?: "Mpivarotra (Offline)",
                    userEmail = user?.email.orEmpty(),
                )
            }
        }
    )

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.syncQuietlyOnResume()
    }

    val isDeviceRevoked by viewModel.isDeviceRevoked.collectAsStateWithLifecycle()
    var revocationHandled by remember(user?.uid) { mutableStateOf(false) }
    LaunchedEffect(isDeviceRevoked) {
        if (isDeviceRevoked && !revocationHandled) {
            revocationHandled = true
            onDeviceRevoked()
            val cm = credentialManager
            if (cm != null) {
                signOut(
                    credentialManager = cm,
                    scope = scope,
                    beforeSignOut = {},
                )
            } else {
                runCatching { Firebase.auth.signOut() }
            }
        }
    }

    val incomingLink by incomingShareLinkFlow.collectAsStateWithLifecycle()
    LaunchedEffect(incomingLink) {
        val link = incomingLink
        if (!link.isNullOrBlank()) {
            viewModel.onIncomingShareLink(link)
            onConsumeIncomingLink()
        }
    }

    val shopSettings by viewModel.shopSettings.collectAsStateWithLifecycle()
    val activeDevices by viewModel.activeDevices.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val partsState by viewModel.partsState.collectAsStateWithLifecycle()
    val movementsState by viewModel.movementsState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val filteredParts by viewModel.filteredParts.collectAsStateWithLifecycle()
    val filteredExpenses by viewModel.filteredExpenses.collectAsStateWithLifecycle()
    val totalExpenses by viewModel.totalExpenses.collectAsStateWithLifecycle()
    val overviewStats by viewModel.overviewStats.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedExpenseCategory by viewModel.selectedExpenseCategory.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val counterMode by viewModel.counterMode.collectAsStateWithLifecycle()
    val counterCart by viewModel.counterCart.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val lastReceipt by viewModel.lastReceipt.collectAsStateWithLifecycle()
    val pendingImportLink by viewModel.pendingImportLink.collectAsStateWithLifecycle()

    var showFullQrDialog by remember { mutableStateOf(false) }
    var showManualImportDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_OVERVIEW
    val showNavigationChrome = currentRoute != ROUTE_SETTINGS

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openSettings() {
        navController.navigate(ROUTE_SETTINGS) {
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp && showNavigationChrome

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && showNavigationChrome) {
                    NavigationBar {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_OVERVIEW,
                    modifier = Modifier.weight(1f).fillMaxSize(),
                ) {
                    composable(ROUTE_OVERVIEW) {
                        OverviewScreen(
                            shopName = shopSettings.shopName,
                            isOnline = isOnline,
                            isSyncing = isSyncing,
                            partsState = partsState,
                            stats = overviewStats,
                            movementsState = movementsState,
                            totalExpenses = totalExpenses,
                            onAlertClick = { filter ->
                                viewModel.applyQuickFilter(filter)
                                navigateToTab(ROUTE_INVENTORY)
                            },
                            onOpenExpenses = { navigateToTab(ROUTE_EXPENSES) },
                            onOpenQrShare = { showFullQrDialog = true },
                            onOpenSettings = ::openSettings,
                            onOpenLedger = { navigateToTab(ROUTE_LEDGER) },
                            onSyncNow = viewModel::syncNow,
                        )
                    }
                    composable(ROUTE_INVENTORY) {
                        InventoryScreen(
                            partsState = partsState,
                            filteredParts = filteredParts,
                            searchQuery = searchQuery,
                            selectedFilter = selectedFilter,
                            selectedCategory = selectedCategory,
                            sortOption = sortOption,
                            shopType = shopSettings.shopType,
                            isBusy = isBusy,
                            onSearchChange = viewModel::updateSearchQuery,
                            onSelectFilter = viewModel::selectFilter,
                            onSelectCategory = viewModel::selectCategory,
                            onSelectSort = viewModel::selectSortOption,
                            onQuickAdjust = { part, delta, type ->
                                viewModel.quickAdjustStock(part, delta, type)
                            },
                            onSavePart = viewModel::savePart,
                            onDeletePart = viewModel::deletePart,
                            onAddToCart = { part ->
                                viewModel.updateCartQuantity(part.id, 1L)
                                navigateToTab(ROUTE_COUNTER)
                            },
                            onLoadEpicerieStarter = viewModel::loadEpicerieStarter,
                            onLoadSparePartsStarter = viewModel::loadSparePartsStarter,
                        )
                    }
                    composable(ROUTE_COUNTER) {
                        CounterScreen(
                            partsState = partsState,
                            mode = counterMode,
                            cart = counterCart,
                            isBusy = isBusy,
                            onModeChange = viewModel::setCounterMode,
                            onUpdateQuantity = viewModel::updateCartQuantity,
                            onSetQuantity = viewModel::setCartQuantity,
                            onQrScanned = viewModel::onQrCodeScannedForCart,
                            onClearCart = viewModel::clearCart,
                            onCommit = viewModel::commitCounter,
                        )
                    }
                    composable(ROUTE_EXPENSES) {
                        ExpensesScreen(
                            expensesState = expensesState,
                            filteredExpenses = filteredExpenses,
                            movementsState = movementsState,
                            selectedCategory = selectedExpenseCategory,
                            isBusy = isBusy,
                            onSelectCategory = viewModel::selectExpenseCategory,
                            onSaveExpense = viewModel::saveExpense,
                            onDeleteExpense = { expense -> viewModel.deleteExpense(expense) },
                            stats = overviewStats,
                        )
                    }
                    composable(ROUTE_LEDGER) {
                        LedgerScreen(
                            partsState = partsState,
                            movementsState = movementsState,
                            isBusy = isBusy,
                            onImportCsv = viewModel::importCsv,
                            onShowFullQr = { showFullQrDialog = true },
                            onOpenLinkImport = { showManualImportDialog = true },
                            onVoidMovement = viewModel::voidMovementWithin24h,
                            onReprintReceipt = viewModel::showReceipt,
                            onOpenSettings = ::openSettings,
                        )
                    }
                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            userEmail = viewModel.userEmail,
                            displayName = viewModel.displayName,
                            settings = shopSettings,
                            activeDevices = activeDevices,
                            isOnline = isOnline,
                            isSyncing = isSyncing,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onSyncNow = viewModel::syncNow,
                            onSaveShopInfo = viewModel::saveShopSettings,
                            onSaveShopType = viewModel::saveShopType,
                            onSelectPrinter = viewModel::selectPrinter,
                            onActivateLicense = viewModel::activateLicense,
                            onExportBackupJson = viewModel::exportFullBackupJson,
                            onRestoreBackupJson = viewModel::restoreFullBackupJson,
                            onDeleteCloudData = viewModel::deleteGmailCloudData,
                            onClearLocalData = viewModel::clearAllLocalDataNow,
                            onSaveApkUrl = viewModel::saveApkDownloadUrl,
                            isSignedIn = viewModel.isCloudSignedIn,
                            onSignInClick = onRequestSignIn,
                            onSignOut = {
                                val cm = credentialManager
                                if (cm != null) {
                                    signOut(
                                        credentialManager = cm,
                                        scope = scope,
                                        beforeSignOut = { viewModel.prepareSignOutCleanup() },
                                    )
                                } else {
                                    scope.launch {
                                        runCatching { viewModel.prepareSignOutCleanup() }
                                        runCatching { Firebase.auth.signOut() }
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    lastReceipt?.let { receipt ->
        ReceiptPrintDialog(
            settings = shopSettings,
            receipt = receipt,
            onOpenSettings = ::openSettings,
            onDismiss = viewModel::dismissReceipt,
        )
    }

    if (showFullQrDialog) {
        val parts = (partsState as? UiState.Success)?.data ?: emptyList()
        val expenses = (expensesState as? UiState.Success)?.data ?: emptyList()
        val shareLink = remember(parts, expenses) {
            ShareLinkHelper.buildShareLink(parts, expenses)
        }
        val isSummaryQr = shareLink.length > ShareLinkHelper.MAX_QR_CHARS
        val qrContent = remember(parts, expenses, shareLink, isSummaryQr) {
            if (isSummaryQr) ShareLinkHelper.buildSummaryQrPayload(parts, expenses) else shareLink
        }
        QrShareDialog(
            title = stringResource(R.string.qr_dialog_title),
            subtitle = "Entana ${parts.size} sy fandaniana ${expenses.size}",
            qrContent = qrContent,
            shareLink = shareLink,
            isSummaryQr = isSummaryQr,
            onDismiss = { showFullQrDialog = false },
        )
    }

    if (showManualImportDialog) {
        ShareLinkImportDialog(
            initialLink = "",
            isBusy = isBusy,
            onDismiss = { showManualImportDialog = false },
            onImport = { link, replaceExisting ->
                viewModel.importShareLink(link, replaceExisting) {
                    showManualImportDialog = false
                }
            },
        )
    }

    pendingImportLink?.let { incoming ->
        ShareLinkImportDialog(
            initialLink = incoming,
            isBusy = isBusy,
            onDismiss = { viewModel.dismissPendingImportLink() },
            onImport = { link, replaceExisting ->
                viewModel.importShareLink(link, replaceExisting) {
                    viewModel.dismissPendingImportLink()
                }
            },
        )
    }
}
