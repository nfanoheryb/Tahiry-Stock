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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.InventoryRepository
import com.example.data.ShareLinkHelper
import com.example.model.UiState
import com.example.ui.components.QrShareDialog
import com.example.ui.components.ShareLinkImportDialog
import com.example.ui.screens.CounterScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.theme.TahiryStockTheme
import com.example.viewmodel.InventoryViewModel
import kotlinx.coroutines.flow.MutableStateFlow

const val ROUTE_OVERVIEW = "overview"
const val ROUTE_INVENTORY = "inventory"
const val ROUTE_COUNTER = "counter"
const val ROUTE_EXPENSES = "expenses"
const val ROUTE_LEDGER = "ledger"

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
                OfflineTahiryShell(
                    incomingShareLinkFlow = incomingShareLink,
                    onConsumeIncomingLink = { incomingShareLink.value = null },
                )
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
private fun OfflineTahiryShell(
    incomingShareLinkFlow: MutableStateFlow<String?>,
    onConsumeIncomingLink: () -> Unit,
) {
    val viewModel: InventoryViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                InventoryViewModel(
                    repository = InventoryRepository(app.applicationContext),
                )
            }
        }
    )

    val incomingLink by incomingShareLinkFlow.collectAsStateWithLifecycle()
    LaunchedEffect(incomingLink) {
        val link = incomingLink
        if (!link.isNullOrBlank()) {
            viewModel.onIncomingShareLink(link)
            onConsumeIncomingLink()
        }
    }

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

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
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
                            onOpenLedger = { navigateToTab(ROUTE_LEDGER) },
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
                        )
                    }
                }
            }
        }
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
            subtitle = "Kojakoja ${parts.size} sy fandaniana ${expenses.size}",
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
