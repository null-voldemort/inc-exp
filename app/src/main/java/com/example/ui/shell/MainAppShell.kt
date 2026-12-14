package com.example.ui.shell

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.di.AppContainer
import com.example.core.network.UserSettings
import com.example.data.model.AppUser
import com.example.domain.model.UserRole
import com.example.ui.admin.AdminScreen
import com.example.ui.admin.AdminSection
import com.example.ui.admin.AdminViewModel
import com.example.ui.auth.AuthActionState
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.ProfileScreen
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.dashboard.DashboardViewModel
import com.example.ui.employees.EmployeeProfileScreen
import com.example.ui.employees.EmployeesScreen
import com.example.ui.employees.EmployeesViewModel
import com.example.ui.finance.FinanceScreen
import com.example.ui.finance.FinanceViewModel
import com.example.ui.transactions.TransactionDetailScreen
import com.example.ui.transactions.TransactionsScreen
import com.example.ui.transactions.TransactionsViewModel
import com.example.ui.wizard.EntryWizardScreen
import com.example.ui.wizard.DynamicExpenseWizardScreen
import com.example.ui.wizard.EntryWizardViewModel
import com.example.ui.statement.StatementScreen
import com.example.ui.statement.StatementViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.text.DateFormat
import java.util.Date

@Serializable
data object DashboardRoute

@Serializable
data object TransactionsRoute

@Serializable
data object EmployeesRoute

@Serializable
data object FinanceRoute

@Serializable
data object MoreRoute

@Serializable
data class EntryWizardRoute(
    val initialKind: String? = null,
    val initialHead: String? = null,
)

@Serializable
data class TransactionDetailRoute(val txId: String)

@Serializable
data class EmployeeProfileRoute(val employeeId: String)

@Serializable
data object AdminRoute

@Serializable
data object StatementRoute

private data class TopTabItem(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val matches: (androidx.navigation.NavDestination?) -> Boolean,
)

@Suppress("DEPRECATION")
private val TOP_TABS = listOf(
    TopTabItem(
        route = DashboardRoute,
        label = "Dashboard",
        icon = Icons.Rounded.Dashboard,
        testTag = "nav_tab_dashboard",
        matches = { it?.hasRoute<DashboardRoute>() == true },
    ),
    TopTabItem(
        route = TransactionsRoute,
        label = "Entries",
        icon = Icons.Rounded.ReceiptLong,
        testTag = "nav_tab_transactions",
        matches = { it?.hasRoute<TransactionsRoute>() == true },
    ),
    TopTabItem(
        route = EmployeesRoute,
        label = "Staff",
        icon = Icons.Rounded.Badge,
        testTag = "nav_tab_employees",
        matches = { it?.hasRoute<EmployeesRoute>() == true },
    ),
    TopTabItem(
        route = FinanceRoute,
        label = "Finance",
        icon = Icons.Rounded.AccountBalanceWallet,
        testTag = "nav_tab_finance",
        matches = { it?.hasRoute<FinanceRoute>() == true },
    ),
    TopTabItem(
        route = MoreRoute,
        label = "More",
        icon = Icons.Rounded.MoreHoriz,
        testTag = "nav_tab_more",
        matches = { it?.hasRoute<MoreRoute>() == true },
    ),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainAppShell(
    container: AppContainer,
    user: AppUser,
    settings: UserSettings,
    authActionState: AuthActionState,
    authViewModel: AuthViewModel,
    isOnline: Boolean,
    onCheckUpdates: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val role = UserRole.fromWire(user.role)
    val navController = rememberNavController()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh the server-owned profile when the app returns to the foreground.
    // This also picks up a theme change made in the web client even when the
    // server deployment does not broadcast a users SSE event for preferences.
    DisposableEffect(lifecycleOwner, authViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) authViewModel.refreshSession()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val dashboardViewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.Factory(container.dashboardRepository),
    )
    val transactionsViewModel: TransactionsViewModel = viewModel(
        factory = TransactionsViewModel.Factory(container.transactionsRepository),
    )
    val employeesViewModel: EmployeesViewModel = viewModel(
        factory = EmployeesViewModel.Factory(container.employeesRepository),
    )
    val financeViewModel: FinanceViewModel = viewModel(
        factory = FinanceViewModel.Factory(container.financeRepository),
    )
    val adminViewModel: AdminViewModel = viewModel(
        factory = AdminViewModel.Factory(container.adminRepository),
    )
    val wizardViewModel: EntryWizardViewModel = viewModel(
        factory = EntryWizardViewModel.Factory(container.api),
    )
    val statementViewModel: StatementViewModel = viewModel(
        factory = StatementViewModel.Factory(container.api, container.transactionsRepository),
    )

    val dashboardState by dashboardViewModel.state.collectAsStateWithLifecycle()
    val transactionsState by transactionsViewModel.state.collectAsStateWithLifecycle()
    val txDetailState by transactionsViewModel.detailState.collectAsStateWithLifecycle()
    val employeesState by employeesViewModel.uiState.collectAsStateWithLifecycle()
    val employeeProfileState by employeesViewModel.profileState.collectAsStateWithLifecycle()
    val financeState by financeViewModel.uiState.collectAsStateWithLifecycle()
    val adminState by adminViewModel.uiState.collectAsStateWithLifecycle()
    val globalLoginTheme by authViewModel.globalLoginTheme.collectAsStateWithLifecycle()
    val wizardState by wizardViewModel.state.collectAsStateWithLifecycle()
    val wizardMasterData by wizardViewModel.masterData.collectAsStateWithLifecycle()
    val wizardLoadingMaster by wizardViewModel.loadingMasterData.collectAsStateWithLifecycle()
    val wizardSavedTx by wizardViewModel.savedTransaction.collectAsStateWithLifecycle()
    val workflowMasterData by wizardViewModel.workflowMasterData.collectAsStateWithLifecycle()
    val workflowState by wizardViewModel.workflowState.collectAsStateWithLifecycle()
    val workflowLoading by wizardViewModel.workflowLoading.collectAsStateWithLifecycle()
    val payrollSummary by wizardViewModel.payrollSummary.collectAsStateWithLifecycle()
    val expenseReturnCandidates by wizardViewModel.expenseReturnCandidates.collectAsStateWithLifecycle()
    val selectedExpenseReturn by wizardViewModel.selectedExpenseReturn.collectAsStateWithLifecycle()
    val expenseReturnSearch by wizardViewModel.expenseReturnSearch.collectAsStateWithLifecycle()
    val expenseReturnLoading by wizardViewModel.expenseReturnLoading.collectAsStateWithLifecycle()
    val statementState by statementViewModel.state.collectAsStateWithLifecycle()

    var wasOnline by remember { mutableStateOf(isOnline) }
    LaunchedEffect(isOnline) {
        val justReconnected = isOnline && !wasOnline
        wasOnline = isOnline
        if (justReconnected) {
            dashboardViewModel.refresh()
            transactionsViewModel.refreshMetadata()
            transactionsViewModel.loadFirstPage()
            employeesViewModel.refresh()
            financeViewModel.refresh()
            wizardViewModel.refreshMasterData()
            wizardViewModel.refreshWorkflowMasterData()
        }
    }

    LaunchedEffect(wizardSavedTx) {
        val created = wizardSavedTx ?: return@LaunchedEffect
        wizardViewModel.consumeSavedTransaction()
        dashboardViewModel.refresh()
        transactionsViewModel.loadFirstPage()
        transactionsViewModel.openTransaction(created.id, created)
        navController.navigate(TransactionDetailRoute(created.id)) {
            popUpTo<EntryWizardRoute> { inclusive = true }
        }
    }

    LaunchedEffect(Unit) {
        container.sseEventManager.events.collect { ev ->
            when (ev.type) {
                "transactions", "fundSources", "locks" -> {
                    dashboardViewModel.refresh()
                    transactionsViewModel.loadFirstPage()
                }
                "inventory" -> {
                    wizardViewModel.refreshWorkflowMasterData()
                }
                "heads", "departments" -> {
                    transactionsViewModel.refreshMetadata()
                    wizardViewModel.refreshMasterData()
                    financeViewModel.refresh()
                }
                "employees" -> {
                    employeesViewModel.refresh()
                    transactionsViewModel.refreshMetadata()
                    wizardViewModel.refreshMasterData()
                }
                "salaries", "advances", "loans", "rent" -> {
                    financeViewModel.refresh()
                }
                "users" -> {
                    authViewModel.refreshSession()
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination
    val showTopLevelChrome = TOP_TABS.any { it.matches(currentDest) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (useRail && showTopLevelChrome) {
            Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                ) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        TOP_TABS.forEach { tab ->
                            val selected = tab.matches(currentDest)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopTab(navController, tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        AppBrandHeader(user = user)
                        OfflineBanner(isOnline = isOnline, lastSyncEpochMs = dashboardState.lastSyncedEpochMs)
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AppNavHost(
                                navController = navController,
                                context = context,
                                user = user,
                                role = role,
                                settings = settings,
                                authActionState = authActionState,
                                authViewModel = authViewModel,
                                dashboardViewModel = dashboardViewModel,
                                dashboardState = dashboardState,
                                transactionsViewModel = transactionsViewModel,
                                transactionsState = transactionsState,
                                txDetailState = txDetailState,
                                employeesViewModel = employeesViewModel,
                                employeesState = employeesState,
                                employeeProfileState = employeeProfileState,
                                financeViewModel = financeViewModel,
                                financeState = financeState,
                                adminViewModel = adminViewModel,
                                adminState = adminState,
                                wizardViewModel = wizardViewModel,
                                wizardState = wizardState,
                                wizardMasterData = wizardMasterData,
                                wizardLoadingMaster = wizardLoadingMaster,
                                workflowState = workflowState,
                                workflowMasterData = workflowMasterData,
                                workflowLoading = workflowLoading,
                                payrollSummary = payrollSummary,
                                expenseReturnCandidates = expenseReturnCandidates,
                                selectedExpenseReturn = selectedExpenseReturn,
                                expenseReturnSearch = expenseReturnSearch,
                                expenseReturnLoading = expenseReturnLoading,
                                globalLoginTheme = globalLoginTheme,
                                statementViewModel = statementViewModel,
                                statementState = statementState,
                                isOnline = isOnline,
                                onCheckUpdates = onCheckUpdates,
                                onClearOfflineCacheAndLogout = {
                                    scope.launch {
                                        container.offlineCacheRepository.clearAll()
                                        authViewModel.logout()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (showTopLevelChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            tonalElevation = 0.dp,
                        ) {
                            TOP_TABS.forEach { tab ->
                                val selected = tab.matches(currentDest)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTopTab(navController, tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = {
                                        Text(
                                            tab.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                letterSpacing = (-0.2).sp,
                                            ),
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                ) {
                    AppBrandHeader(user = user)
                    OfflineBanner(isOnline = isOnline, lastSyncEpochMs = dashboardState.lastSyncedEpochMs)
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AppNavHost(
                            navController = navController,
                            context = context,
                            user = user,
                            role = role,
                            settings = settings,
                            authActionState = authActionState,
                            authViewModel = authViewModel,
                            dashboardViewModel = dashboardViewModel,
                            dashboardState = dashboardState,
                            transactionsViewModel = transactionsViewModel,
                            transactionsState = transactionsState,
                            txDetailState = txDetailState,
                            employeesViewModel = employeesViewModel,
                            employeesState = employeesState,
                            employeeProfileState = employeeProfileState,
                            financeViewModel = financeViewModel,
                            financeState = financeState,
                            adminViewModel = adminViewModel,
                            adminState = adminState,
                            wizardViewModel = wizardViewModel,
                            wizardState = wizardState,
                            wizardMasterData = wizardMasterData,
                            wizardLoadingMaster = wizardLoadingMaster,
                            workflowState = workflowState,
                            workflowMasterData = workflowMasterData,
                            workflowLoading = workflowLoading,
                            payrollSummary = payrollSummary,
                            expenseReturnCandidates = expenseReturnCandidates,
                            selectedExpenseReturn = selectedExpenseReturn,
                            expenseReturnSearch = expenseReturnSearch,
                            expenseReturnLoading = expenseReturnLoading,
                            globalLoginTheme = globalLoginTheme,
                            statementViewModel = statementViewModel,
                            statementState = statementState,
                            isOnline = isOnline,
                            onCheckUpdates = onCheckUpdates,
                            onClearOfflineCacheAndLogout = {
                                scope.launch {
                                    container.offlineCacheRepository.clearAll()
                                    authViewModel.logout()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppBrandHeader(user: AppUser) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text("Income & Expense", style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text("Finance workspace", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (user.displayName.isNotBlank()) {
                Text(user.displayName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun OfflineBanner(isOnline: Boolean, lastSyncEpochMs: Long) {
    if (isOnline) return
    val syncSuffix = if (lastSyncEpochMs > 0L) {
        val formatted = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(lastSyncEpochMs))
        " (last sync $formatted)"
    } else {
        ""
    }
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_status_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                text = "Offline — showing saved data$syncSuffix",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    context: android.content.Context,
    user: AppUser,
    role: UserRole,
    settings: UserSettings,
    authActionState: AuthActionState,
    authViewModel: AuthViewModel,
    dashboardViewModel: DashboardViewModel,
    dashboardState: com.example.ui.dashboard.DashboardUiState,
    transactionsViewModel: TransactionsViewModel,
    transactionsState: com.example.ui.transactions.TransactionsUiState,
    txDetailState: com.example.ui.transactions.TransactionDetailUiState,
    employeesViewModel: EmployeesViewModel,
    employeesState: com.example.ui.employees.EmployeesUiState,
    employeeProfileState: com.example.ui.employees.EmployeeProfileUiState,
    financeViewModel: FinanceViewModel,
    financeState: com.example.ui.finance.FinanceUiState,
    adminViewModel: AdminViewModel,
    adminState: com.example.ui.admin.AdminUiState,
    wizardViewModel: EntryWizardViewModel,
    wizardState: com.example.domain.wizard.EntryWizardUiState,
    wizardMasterData: com.example.domain.wizard.WizardMasterData,
    wizardLoadingMaster: Boolean,
    workflowState: com.example.domain.wizard.WorkflowEntryUiState,
    workflowMasterData: com.example.domain.wizard.WorkflowEntryMasterData,
    workflowLoading: Boolean,
    payrollSummary: com.example.data.model.EmployeePayrollSummary?,
    expenseReturnCandidates: List<com.example.data.model.ExpenseReturnCandidate>,
    selectedExpenseReturn: com.example.data.model.ExpenseReturnCandidate?,
    expenseReturnSearch: String,
    expenseReturnLoading: Boolean,
    globalLoginTheme: String?,
    statementViewModel: StatementViewModel,
    statementState: com.example.ui.statement.StatementUiState,
    isOnline: Boolean,
    onCheckUpdates: () -> Unit,
    onClearOfflineCacheAndLogout: () -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = DashboardRoute,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable<DashboardRoute> {
            LaunchedEffect(Unit) { dashboardViewModel.refresh() }
            DashboardScreen(
                state = dashboardState,
                canEdit = role.canEdit,
                isOnline = isOnline,
                onSelectMode = { dashboardViewModel.selectMode(it) },
                onStepPeriod = { dashboardViewModel.stepPeriod(it) },
                onSetCustomRange = { f, t -> dashboardViewModel.setCustomRange(f, t) },
                onRefresh = { dashboardViewModel.refresh(isPullToRefresh = true) },
                onNewEntry = {
                    wizardViewModel.resetWizard()
                    navController.navigate(EntryWizardRoute())
                },
                onOpenTransaction = { tx ->
                    transactionsViewModel.openTransaction(tx.id, tx)
                    navController.navigate(TransactionDetailRoute(tx.id))
                },
                onViewAllTransactions = { navigateToTopTab(navController, TransactionsRoute) },
            )
        }

        composable<TransactionsRoute> {
            LaunchedEffect(Unit) {
                transactionsViewModel.refreshMetadata()
                transactionsViewModel.loadFirstPage()
            }
            TransactionsScreen(
                state = transactionsState,
                canEdit = role.canEdit,
                onSearchChange = { transactionsViewModel.updateSearch(it) },
                onApplyFilter = { transactionsViewModel.applyFilter(it) },
                onClearFilters = { transactionsViewModel.clearFilters() },
                onLoadNextPage = { transactionsViewModel.loadNextPage() },
                onExportToStream = { format, label, out ->
                    transactionsViewModel.export(format, label, out)
                },
                onOpenTransaction = { tx ->
                    transactionsViewModel.openTransaction(tx.id, tx)
                    navController.navigate(TransactionDetailRoute(tx.id))
                },
                onNewEntry = {
                    wizardViewModel.resetWizard()
                    navController.navigate(EntryWizardRoute())
                },
            )
        }

        composable<EmployeesRoute> {
            LaunchedEffect(Unit) { employeesViewModel.refresh(isPullToRefresh = false) }
            EmployeesScreen(
                state = employeesState,
                isAdmin = role.isAdmin,
                isOnline = isOnline,
                onRefresh = { employeesViewModel.refresh(isPullToRefresh = true) },
                onSearchChange = { employeesViewModel.setSearch(it) },
                onStatusFilterChange = { employeesViewModel.setStatusFilter(it) },
                onBranchFilterChange = { employeesViewModel.setBranchFilter(it) },
                onOpenEmployee = { emp ->
                    employeesViewModel.openEmployeeProfile(emp.id)
                    navController.navigate(EmployeeProfileRoute(emp.id))
                },
                onSaveEmployee = { editingId, req, onDone ->
                    employeesViewModel.saveEmployee(editingId, req) { onDone() }
                },
                departments = adminState.departments.filter { it.active && it.division != "ict" },
            )
        }

        composable<FinanceRoute> {
            LaunchedEffect(Unit) { financeViewModel.refresh(isPullToRefresh = false) }
            FinanceScreen(
                state = financeState,
                isAdmin = role.isAdmin,
                canEdit = role.canEdit,
                isOnline = isOnline,
                onSelectTab = { financeViewModel.selectTab(it) },
                onRefresh = { financeViewModel.refresh(isPullToRefresh = true) },
                onStepSalaryMonth = { financeViewModel.stepSalaryMonth(it) },
                onStepRentMonth = { financeViewModel.stepRentMonth(it) },
                onLoanFilterChange = { financeViewModel.setLoanFilter(it) },
                onLoanSearchChange = { financeViewModel.setLoanSearch(it) },
                onRentCategoryChange = { financeViewModel.setRentCategoryFilter(it) },
                onRentStatusChange = { financeViewModel.setRentStatusFilter(it) },
                onRentSearchChange = { financeViewModel.setRentSearch(it) },
                onOpenPaymentSlip = { financeViewModel.openPaymentSlip(it) },
                onDismissPaymentSlip = { financeViewModel.dismissPaymentSlip() },
                onOpenTransactionId = { txId ->
                    transactionsViewModel.openTransaction(txId, null)
                    navController.navigate(TransactionDetailRoute(txId))
                },
                onSaveRentItem = { editingId, req, onDone ->
                    financeViewModel.saveRentItem(editingId, req, onDone)
                },
                onDeleteRentItem = { financeViewModel.deleteRentItem(it) },
                onOpenEntryWizard = {
                    wizardViewModel.resetWizard()
                    navController.navigate(EntryWizardRoute(initialKind = "expense"))
                },
            )
        }

        composable<MoreRoute> {
            ProfileScreen(
                user = user,
                settings = settings,
                actionState = authActionState,
                onSaveProfile = { d, u, curPw, ph, em, photo ->
                    authViewModel.updateProfile(user, d, u, curPw, ph, em, photo)
                },
                onPickPhoto = { uri, onPrepared ->
                    authViewModel.uploadProfilePhotoFromUri(context, uri, onPrepared)
                },
                onSelectTheme = { authViewModel.updateTheme(it) },
                onChangePassword = { cur, nxt, cnf ->
                    authViewModel.changePassword(cur, nxt, cnf, user.username)
                },
                onToggleBiometric = { authViewModel.setBiometricLockEnabled(it) },
                onToggleFlagSecure = { authViewModel.setFlagSecureEnabled(it) },
                onCheckUpdates = onCheckUpdates,
                onLogout = { authViewModel.logout() },
                onLogoutAll = { authViewModel.logoutAll() },
                onOpenAdmin = if (role.isAdmin) {
                    {
                        adminViewModel.openSection(AdminSection.HUB)
                        navController.navigate(AdminRoute)
                    }
                } else {
                    null
                },
                onOpenStatement = { navController.navigate(StatementRoute) },
            )
        }

        composable<StatementRoute> {
            LaunchedEffect(Unit) { statementViewModel.refresh() }
            StatementScreen(
                state = statementState,
                isAdmin = role.isAdmin,
                onPrevious = { statementViewModel.stepMonth(-1) },
                onNext = { statementViewModel.stepMonth(1) },
                onRefresh = { statementViewModel.refresh() },
                onLock = { statementViewModel.lockMonth() },
                onUnlock = { reason, password -> statementViewModel.unlockMonth(reason, password) },
                onApplyPreset = { statementViewModel.applyPreset(it) },
                onEditRange = { from, to -> statementViewModel.editRange(from, to) },
                onApplyRange = { from, to -> statementViewModel.setRange(from, to) },
                onExport = { format, label, output -> statementViewModel.export(format, label, output) },
                onOpenAllRecords = { from, to ->
                    transactionsViewModel.applyFilter { it.copy(from = from, to = to, kind = "all", head = null) }
                    navigateToTopTab(navController, TransactionsRoute)
                },
                onOpenBucket = { kind, head, from, to ->
                    transactionsViewModel.applyFilter { it.copy(from = from, to = to, kind = kind, head = head) }
                    navigateToTopTab(navController, TransactionsRoute)
                },
            )
        }

        composable<EntryWizardRoute> { backStackEntry ->
            LaunchedEffect(Unit) {
                wizardViewModel.refreshMasterData()
                wizardViewModel.refreshWorkflowMasterData()
            }
            val args = backStackEntry.toRoute<EntryWizardRoute>()
            LaunchedEffect(args.initialKind, args.initialHead) {
                wizardViewModel.applyInitialPreselection(args.initialKind, args.initialHead)
            }
            if (wizardState.kind == "expense") {
                DynamicExpenseWizardScreen(
                    state = workflowState,
                    masterData = workflowMasterData,
                    loading = workflowLoading,
                    isOnline = isOnline,
                    payrollSummary = payrollSummary,
                    onBack = { wizardViewModel.workflowBack() },
                    onClose = { navController.popBackStack() },
                    onRefresh = { wizardViewModel.refreshWorkflowMasterData() },
                    onSelectCategory = { wizardViewModel.selectWorkflowCategory(it) },
                    onDateChange = { wizardViewModel.setWorkflowDate(it) },
                    onAnswerChange = { key, value -> wizardViewModel.setWorkflowAnswer(key, value) },
                    onLineChange = { key, index, line -> wizardViewModel.setWorkflowLine(key, index, line) },
                    onAddLine = { wizardViewModel.addWorkflowLine(it) },
                    onRemoveLine = { key, index -> wizardViewModel.removeWorkflowLine(key, index) },
                    onNext = { wizardViewModel.workflowNext() },
                    onSubmit = { wizardViewModel.submitWorkflowExpense(isOnline) },
                    onAttachReceipt = { wizardViewModel.attachWorkflowFromUri(context, it) },
                    onRemoveReceipt = { wizardViewModel.removeWorkflowReceipt() },
                )
            } else {
                EntryWizardScreen(
                    state = wizardState,
                    masterData = wizardMasterData,
                    loadingMasterData = wizardLoadingMaster,
                    isOnline = isOnline,
                    expenseReturnCandidates = expenseReturnCandidates,
                    selectedExpenseReturn = selectedExpenseReturn,
                    expenseReturnSearch = expenseReturnSearch,
                    expenseReturnLoading = expenseReturnLoading,
                    onExpenseReturnSearchChange = { wizardViewModel.setExpenseReturnSearch(it) },
                    onRefreshExpenseReturnCandidates = { wizardViewModel.refreshExpenseReturnCandidates() },
                    onSelectOriginalExpense = { wizardViewModel.selectOriginalExpense(it) },
                    onSelectKind = { wizardViewModel.selectKind(it) },
                    onSelectIncomeCategory = { wizardViewModel.selectIncomeCategory(it) },
                    onSelectChannel = { wizardViewModel.selectChannel(it) },
                    onSelectBank = { wizardViewModel.selectBank(it) },
                    onSelectBranch = { wizardViewModel.selectBranch(it) },
                    onUpdateSource = { wizardViewModel.updateSource(it) },
                    onSelectMethod = { wizardViewModel.selectMethod(it) },
                    onSelectPayVia = { wizardViewModel.selectPayVia(it) },
                    onSelectMobileProvider = { wizardViewModel.selectMobileProvider(it) },
                    onSelectFundSource = { wizardViewModel.selectFundSource(it) },
                    onSelectDepartment = { wizardViewModel.selectDepartment(it) },
                    onSelectCategory = { wizardViewModel.selectCategory(it) },
                    onSelectPerson = { wizardViewModel.selectPerson(it) },
                    onSelectLoan = { wizardViewModel.selectLoan(it) },
                    onUpdateRemarks = { wizardViewModel.updateRemarks(it) },
                    onUpdateAmount = { wizardViewModel.updateAmount(it) },
                    onUpdateTxDate = { wizardViewModel.updateTxDate(it) },
                    onUpdateMonthKey = { wizardViewModel.updateMonthKey(it) },
                    onAttachUri = { wizardViewModel.attachFromUri(context, it) },
                    onAttachCameraFile = { wizardViewModel.attachFromCameraFile(it) },
                    onRemoveReceipt = { wizardViewModel.removeReceipt() },
                    onNext = { wizardViewModel.goNext() },
                    onBack = { wizardViewModel.goBack() },
                    onJumpTo = { wizardViewModel.jumpTo(it) },
                    onSubmit = { wizardViewModel.submitEntry(isOnline) },
                    onClose = { navController.popBackStack() },
                )
            }
        }

        composable<TransactionDetailRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<TransactionDetailRoute>()
            LaunchedEffect(route.txId) {
                if (txDetailState.transaction?.id != route.txId && !txDetailState.loading) {
                    transactionsViewModel.openTransaction(route.txId, null)
                }
            }
            TransactionDetailScreen(
                detailState = txDetailState,
                userRole = role,
                isOnline = isOnline,
                onBack = { navController.popBackStack() },
                onEdit = { id, req -> transactionsViewModel.editTransaction(id, req) },
                onVerifyOrFlag = { id, status, note ->
                    transactionsViewModel.verifyOrFlag(id, status, note)
                },
                onVoid = { id, reason -> transactionsViewModel.voidTransaction(id, reason) },
                onRestore = { id -> transactionsViewModel.restoreTransaction(id) },
                metadata = transactionsState.metadata,
            )
        }

        composable<EmployeeProfileRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<EmployeeProfileRoute>()
            LaunchedEffect(route.employeeId) {
                if (employeeProfileState.employee?.id != route.employeeId && !employeeProfileState.loading) {
                    employeesViewModel.openEmployeeProfile(route.employeeId)
                }
            }
            EmployeeProfileScreen(
                state = employeeProfileState,
                isAdmin = role.isAdmin,
                isOnline = isOnline,
                onBack = { navController.popBackStack() },
                onSelectDocFilter = { employeesViewModel.setDocFilter(it) },
                onSaveEmployee = { empId, req, onDone ->
                    employeesViewModel.saveEmployee(empId, req) { onDone() }
                },
                onUploadDocument = { empId, req, onDone ->
                    employeesViewModel.uploadDocument(empId, req, onDone)
                },
                onDeleteDocument = { empId, docId ->
                    employeesViewModel.deleteDocument(empId, docId)
                },
                onDownloadDocument = { empId, docId ->
                    employeesViewModel.downloadDocument(empId, docId)
                },
                onOpenTransaction = { tx ->
                    transactionsViewModel.openTransaction(tx.id, tx)
                    navController.navigate(TransactionDetailRoute(tx.id))
                },
                onLoadMoreTransactions = { employeesViewModel.loadMoreEmployeeTransactions() },
                departments = adminState.departments.filter { it.active && it.division != "ict" },
                branchOptions = (adminState.departments.filter { it.active && it.division != "ict" }.map { it.name } + employeesState.branches).distinct().sorted(),
            )
        }

        composable<AdminRoute> {
            AdminScreen(
                state = adminState,
                userRole = role,
                currentUserId = user.id,
                isOnline = isOnline,
                onOpenSection = { adminViewModel.openSection(it) },
                onBack = { navController.popBackStack() },
                viewModel = adminViewModel,
                onOpenTransactionId = { txId ->
                    transactionsViewModel.openTransaction(txId, null)
                    navController.navigate(TransactionDetailRoute(txId))
                },
                onFactoryReset = onClearOfflineCacheAndLogout,
                globalLoginTheme = globalLoginTheme,
                globalThemeActionState = authActionState,
                onUpdateGlobalLoginTheme = authViewModel::updateGlobalLoginTheme,
            )
        }
    }
}

private fun navigateToTopTab(navController: NavHostController, route: Any) {
    navController.navigate(route) {
        // Match the web shell: switching tabs starts the destination at the top rather
        // than restoring an old scroll offset. ViewModel-backed filters/data remain intact.
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = false
        }
        launchSingleTop = true
        restoreState = false
    }
}
