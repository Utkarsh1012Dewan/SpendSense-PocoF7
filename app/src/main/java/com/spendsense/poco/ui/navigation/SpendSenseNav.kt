package com.spendsense.poco.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.spendsense.poco.data.db.TransactionEntity
import com.spendsense.poco.sms.GoogleMessagesListenerService
import com.spendsense.poco.ui.components.AddCashSheet
import com.spendsense.poco.ui.components.CategorizeUnknownSheet
import com.spendsense.poco.ui.components.CreateCategoryDialog
import com.spendsense.poco.ui.screens.ActivityScreen
import com.spendsense.poco.ui.screens.CategoriesScreen
import com.spendsense.poco.ui.screens.CategoryDetailScreen
import com.spendsense.poco.ui.screens.HomeScreen
import com.spendsense.poco.ui.screens.ParserTesterScreen
import com.spendsense.poco.ui.screens.RulesScreen
import com.spendsense.poco.ui.screens.SettingsScreen
import com.spendsense.poco.ui.screens.UnknownScreen
import com.spendsense.poco.ui.viewmodel.MainViewModel

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val BOTTOM_TABS = listOf(
    BottomTab("home", "Home", Icons.Rounded.Home),
    BottomTab("activity", "Activity", Icons.AutoMirrored.Rounded.ReceiptLong),
    BottomTab("unknown", "Unknown", Icons.AutoMirrored.Rounded.HelpOutline),
    BottomTab("categories", "Sections", Icons.Rounded.Category),
    BottomTab("settings", "Setup", Icons.Rounded.Tune)
)

@Composable
fun SpendSenseRoot(
    viewModel: MainViewModel,
    requestedTab: String? = null,
    onTabHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val summary by viewModel.monthlySummary.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val categoryMap by viewModel.categoryMap.collectAsStateWithLifecycle()
    val allTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val unknownTransactions by viewModel.unknownTransactions.collectAsStateWithLifecycle()
    val unknownCount by viewModel.unknownCount.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val demoCount by viewModel.demoCount.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val liveAlerts by viewModel.liveAlertsEnabled.collectAsStateWithLifecycle()
    val includeTransfers by viewModel.includeTransfers.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    val lastImportSummary by viewModel.lastImportSummary.collectAsStateWithLifecycle()
    val parserPreview by viewModel.parserPreview.collectAsStateWithLifecycle()

    var showAddCashSheet by remember { mutableStateOf(false) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

    var listenerEnabled by remember {
        mutableStateOf(GoogleMessagesListenerService.isNotificationAccessEnabled(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerEnabled = GoogleMessagesListenerService.isNotificationAccessEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(requestedTab) {
        if (!requestedTab.isNullOrBlank()) {
            navController.navigate(requestedTab) {
                popUpTo("home") { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            onTabHandled()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            val result = snackbarHostState.showSnackbar(
                message = msg.text,
                actionLabel = if (msg.undoFeedback != null) "Undo" else null,
                duration = if (msg.undoFeedback != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && msg.undoFeedback != null) {
                viewModel.undoCategorize(msg.undoFeedback)
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in BOTTOM_TABS.map { it.route }
    val showFab = currentRoute in setOf("home", "activity", "unknown", "categories")

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (showFab) {
                ExtendedFloatingActionButton(
                    onClick = { showAddCashSheet = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Add Cash") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    BOTTOM_TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTab(tab.route) },
                            icon = {
                                if (tab.route == "unknown" && unknownCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = MaterialTheme.colorScheme.tertiary,
                                                contentColor = MaterialTheme.colorScheme.onTertiary
                                            ) {
                                                Text(if (unknownCount > 99) "99+" else "$unknownCount")
                                            }
                                        }
                                    ) {
                                        Icon(tab.icon, contentDescription = tab.label)
                                    }
                                } else {
                                    Icon(tab.icon, contentDescription = tab.label)
                                }
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = "home"
            ) {
                composable("home") {
                    HomeScreen(
                        selectedMonth = selectedMonth,
                        summary = summary,
                        categoryMap = categoryMap,
                        globalUnknownCount = unknownCount,
                        listenerEnabled = listenerEnabled,
                        hasAnyTransactions = allTransactions.isNotEmpty(),
                        onPreviousMonth = viewModel::previousMonth,
                        onNextMonth = viewModel::nextMonth,
                        onOpenUnknown = { navigateTab("unknown") },
                        onOpenActivity = { navigateTab("activity") },
                        onOpenCategories = { navigateTab("categories") },
                        onOpenCategoryDetail = { id -> navController.navigate("category/$id") },
                        onOpenSettings = { navigateTab("settings") },
                        onTransactionClick = { tx -> editingTransaction = tx },
                        onLoadDemoData = viewModel::loadDemoData,
                        onAddCashClick = { showAddCashSheet = true }
                    )
                }

                composable("activity") {
                    ActivityScreen(
                        transactions = allTransactions,
                        categoryMap = categoryMap,
                        onTransactionClick = { tx -> editingTransaction = tx }
                    )
                }

                composable("unknown") {
                    UnknownScreen(
                        unknownTransactions = unknownTransactions,
                        ruleCount = rules.size,
                        onCategorizeClick = { tx -> editingTransaction = tx },
                        onMarkTransferClick = viewModel::markAsTransfer,
                        onOpenRules = { navController.navigate("rules") },
                        onReapplyRules = viewModel::reapplyAllRules
                    )
                }

                composable("categories") {
                    CategoriesScreen(
                        selectedMonth = selectedMonth,
                        categories = categories,
                        monthTransactions = summary.monthTransactions,
                        onCategoryClick = { id -> navController.navigate("category/$id") },
                        onAddCategoryClick = { showCreateCategoryDialog = true }
                    )
                }

                composable("settings") {
                    SettingsScreen(
                        ruleCount = rules.size,
                        demoCount = demoCount,
                        isDarkMode = isDarkMode,
                        liveAlertsEnabled = liveAlerts,
                        includeTransfers = includeTransfers,
                        isImporting = isImporting,
                        lastImportSummary = lastImportSummary,
                        onToggleDarkMode = viewModel::toggleDarkMode,
                        onToggleLiveAlerts = viewModel::toggleLiveAlerts,
                        onToggleIncludeTransfers = viewModel::toggleIncludeTransfers,
                        onImportSms = viewModel::importPastSms,
                        onOpenRules = { navController.navigate("rules") },
                        onOpenParserTester = { navController.navigate("parser_tester") },
                        onLoadDemoData = viewModel::loadDemoData,
                        onClearDemoData = viewModel::clearDemoData,
                        onExportCsvContent = viewModel::exportCsv,
                        onNotify = viewModel::notifyMessage
                    )
                }

                composable(
                    route = "category/{categoryId}",
                    arguments = listOf(navArgument("categoryId") { type = NavType.StringType })
                ) { entry ->
                    val categoryId = entry.arguments?.getString("categoryId")
                    val category = categoryId?.let { categoryMap[it] }
                    if (categoryId == null || category == null) {
                        LaunchedEffect(Unit) { navController.popBackStack() }
                        return@composable
                    }
                    val catTx = remember(allTransactions, categoryId) {
                        allTransactions.filter { it.categoryId == categoryId }
                    }
                    CategoryDetailScreen(
                        category = category,
                        transactions = catTx,
                        onBack = { navController.popBackStack() },
                        onTransactionClick = { tx -> editingTransaction = tx },
                        onUpdateBudget = { budget -> viewModel.updateBudget(categoryId, budget) },
                        onDeleteCustomCategory = { viewModel.deleteCustomCategory(categoryId) }
                    )
                }

                composable("rules") {
                    RulesScreen(
                        rules = rules,
                        categories = categories,
                        onBack = { navController.popBackStack() },
                        onAddRule = viewModel::addManualRule,
                        onToggleRule = viewModel::toggleRule,
                        onDeleteRule = viewModel::deleteRule
                    )
                }

                composable("parser_tester") {
                    ParserTesterScreen(
                        previewState = parserPreview,
                        categoryMap = categoryMap,
                        onBack = { navController.popBackStack() },
                        onTestMessage = viewModel::testMessageParser,
                        onIngestMessage = viewModel::ingestTestMessageNow
                    )
                }
            }
        }
    }

    if (showAddCashSheet) {
        AddCashSheet(
            categories = categories,
            onDismiss = { showAddCashSheet = false },
            onSave = { amount, type, catId, merchant, method, note, ts ->
                viewModel.addManualTransaction(amount, type, catId, merchant, method, note, ts)
                showAddCashSheet = false
            },
            onRequestCreateCategory = { showCreateCategoryDialog = true }
        )
    }

    editingTransaction?.let { tx ->
        CategorizeUnknownSheet(
            transaction = tx,
            categories = categories,
            countMatchingUnknowns = viewModel::countMatchingUnknowns,
            onDismiss = { editingTransaction = null },
            onSave = { catId, displayMerchant, note, rememberRule, matchType, pattern, retro ->
                viewModel.categorizeTransaction(
                    transaction = tx,
                    categoryId = catId,
                    displayMerchant = displayMerchant,
                    note = note,
                    rememberRule = rememberRule,
                    matchType = matchType,
                    rulePattern = pattern,
                    applyToExistingUnknowns = retro
                )
                editingTransaction = null
            },
            onDelete = {
                viewModel.deleteTransaction(tx.id)
                editingTransaction = null
            },
            onRequestCreateCategory = { showCreateCategoryDialog = true }
        )
    }

    if (showCreateCategoryDialog) {
        CreateCategoryDialog(
            onDismiss = { showCreateCategoryDialog = false },
            onCreate = { name, iconKey, colorHex, budget ->
                viewModel.createCategory(name, iconKey, colorHex, budget)
                showCreateCategoryDialog = false
            }
        )
    }
}
