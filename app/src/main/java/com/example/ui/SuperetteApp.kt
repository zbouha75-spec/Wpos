package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.StoreConfig
import com.example.model.StoreConstants
import com.example.model.UiState
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.ReportsAndSettingsScreen
import com.example.viewmodel.SuperetteViewModel

const val ROUTE_POS = "pos"
const val ROUTE_PRODUCTS = "products"
const val ROUTE_CUSTOMERS = "customers"
const val ROUTE_REPORTS = "reports"
const val ROUTE_ASSISTANT = "assistant"

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val NAV_ITEMS = listOf(
    NavDestinationItem(ROUTE_POS, "البيع", Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale),
    NavDestinationItem(ROUTE_PRODUCTS, "المنتجات", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    NavDestinationItem(ROUTE_CUSTOMERS, "الكريدي", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    NavDestinationItem(ROUTE_REPORTS, "التقارير", Icons.Filled.Assessment, Icons.Outlined.Assessment),
    NavDestinationItem(ROUTE_ASSISTANT, "المساعد", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperetteAppShell(
    viewModel: SuperetteViewModel,
) {

    val storeConfigState by viewModel.storeConfigState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val priceHistoryState by viewModel.priceHistoryState.collectAsStateWithLifecycle()
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val invoicesState by viewModel.invoicesState.collectAsStateWithLifecycle()
    val creditTxState by viewModel.creditTxState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()

    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val scanLookup by viewModel.scanLookup.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isActionBusy.collectAsStateWithLifecycle()
    val chatTurns by viewModel.chatTurns.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val customerFacingMode by viewModel.customerFacingMode.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    var showSetupDialog by remember { mutableStateOf(false) }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val activeConfig = (storeConfigState as? UiState.Success)?.data
        ?: StoreConfig()
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val priceHistory = (priceHistoryState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()
    val creditTxs = (creditTxState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    val lowStockCount = remember(products) { products.count { it.isLowStock } }
    val creditAlertsCount = remember(customers, activeConfig) {
        customers.count { it.exceedsLimit || it.isOverdue(activeConfig.overdueDaysThreshold) }
    }

    val firstError = listOf(
        storeConfigState,
        productsState,
        customersState,
        invoicesState,
        creditTxState,
    ).filterIsInstance<UiState.Error>().firstOrNull()

    if (showSetupDialog) {
        StoreSetupDialog(
            initial = activeConfig,
            onDismiss = { showSetupDialog = false },
            onSave = { name, region, limit, days, pin ->
                viewModel.saveStoreConfig(name, region, limit, days, pin) { ok ->
                    if (ok) showSetupDialog = false
                }
            },
        )
    }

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
        val useRail = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Store,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(6.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = activeConfig.storeName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${activeConfig.region} • حد الدين ${StoreConstants.formatDa(activeConfig.defaultCreditLimitDa)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    actions = {
                        if (storeConfigState is UiState.Success && (storeConfigState as UiState.Success<StoreConfig?>).data == null) {
                            OutlinedButton(
                                onClick = { showSetupDialog = true },
                                modifier = Modifier.padding(end = 8.dp),
                            ) {
                                Text("تخصيص السبيرة")
                            }
                        } else {
                            IconButton(onClick = { showSetupDialog = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "تعديل اسم السبيرة")
                            }
                        }
                    },
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            val badgeCount = when (item.route) {
                                ROUTE_POS -> cartItems.size
                                ROUTE_PRODUCTS -> lowStockCount
                                ROUTE_CUSTOMERS -> creditAlertsCount
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text(badgeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                        )
                                    }
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.route}"),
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
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            val badgeCount = when (item.route) {
                                ROUTE_POS -> cartItems.size
                                ROUTE_PRODUCTS -> lowStockCount
                                ROUTE_CUSTOMERS -> creditAlertsCount
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text(badgeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                        )
                                    }
                                },
                                label = { Text(item.label) },
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (firstError != null) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = firstError.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    val isInitialLoading = productsState is UiState.Loading && customersState is UiState.Loading
                    if (isInitialLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.size(10.dp))
                                Text("جارٍ تحميل بيانات السبيرة...")
                            }
                        }
                    } else {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_POS,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            composable(ROUTE_POS) {
                                PosScreen(
                                    viewModel = viewModel,
                                    products = products,
                                    customers = customers,
                                    storeConfig = activeConfig,
                                    cartItems = cartItems,
                                    scanLookup = scanLookup,
                                    isBusy = isBusy,
                                )
                            }
                            composable(ROUTE_PRODUCTS) {
                                ProductsScreen(
                                    viewModel = viewModel,
                                    products = products,
                                    priceHistory = priceHistory,
                                )
                            }
                            composable(ROUTE_CUSTOMERS) {
                                CustomersScreen(
                                    viewModel = viewModel,
                                    customers = customers,
                                    creditTransactions = creditTxs,
                                    storeConfig = activeConfig,
                                )
                            }
                            composable(ROUTE_REPORTS) {
                                ReportsAndSettingsScreen(
                                    viewModel = viewModel,
                                    storeConfig = activeConfig,
                                    products = products,
                                    invoices = invoices,
                                    creditTransactions = creditTxs,
                                    auditLogs = auditLogs,
                                )
                            }
                            composable(ROUTE_ASSISTANT) {
                                AssistantScreen(
                                    viewModel = viewModel,
                                    storeConfig = activeConfig,
                                    chatTurns = chatTurns,
                                    aiState = aiState,
                                    customerFacingMode = customerFacingMode,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreSetupDialog(
    initial: StoreConfig,
    onDismiss: () -> Unit,
    onSave: (name: String, region: String, limit: Double, days: Long, pin: String) -> Unit,
) {
    var name by remember { mutableStateOf(initial.storeName) }
    var region by remember { mutableStateOf(initial.region) }
    var limitText by remember { mutableStateOf(StoreConstants.formatQty(initial.defaultCreditLimitDa)) }
    var daysText by remember { mutableStateOf(initial.overdueDaysThreshold.toString()) }
    var pin by remember { mutableStateOf(initial.ownerPin) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تخصيص بيانات السبيرة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم السبيرة *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = region,
                    onValueChange = { region = it },
                    label = { Text("المنطقة / الحي") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = { Text("حد الدين الافتراضي DA") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = daysText,
                        onValueChange = { daysText = it },
                        label = { Text("أيام التأخير") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f),
                    )
                }
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it },
                    label = { Text("رمز تأكيد صاحب المحل") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        region,
                        limitText.toDoubleOrNull() ?: 5000.0,
                        (daysText.toLongOrNull() ?: 15L).coerceIn(1L, 365L),
                        pin,
                    )
                },
                enabled = name.isNotBlank() && pin.length >= 4,
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
