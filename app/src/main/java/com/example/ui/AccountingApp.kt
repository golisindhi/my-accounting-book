package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.AdminEntity
import com.example.ui.screens.AdminLoginScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.PartyDetailScreen
import com.example.ui.screens.PaymentEntryScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.PurchaseBillEntryScreen
import com.example.ui.screens.PurchaseBillsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AccountingBookTheme
import com.example.util.LocalAppStrings
import com.example.util.stringsForLanguage

object Routes {
    const val HOME = "home"
    const val PARTIES = "parties"
    const val BILLS = "bills"
    const val PAYMENTS = "payments"
    const val SETTINGS = "settings"

    const val PARTY_DETAIL = "party_detail/{partyId}"
    const val BILL_ENTRY = "bill_entry?billId={billId}&partyId={partyId}&scan={scan}"
    const val PAYMENT_ENTRY = "payment_entry?paymentId={paymentId}&partyId={partyId}"
    const val REPORTS = "reports"

    fun partyDetail(partyId: Long) = "party_detail/$partyId"
    fun billEntry(billId: Long = -1L, partyId: Long = -1L, scan: Boolean = false) =
        "bill_entry?billId=$billId&partyId=$partyId&scan=$scan"

    fun paymentEntry(paymentId: Long = -1L, partyId: Long = -1L) =
        "payment_entry?paymentId=$paymentId&partyId=$partyId"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun AccountingBookApp(viewModel: AccountingViewModel) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val isGujarati = settings.languageCode == "gu"
    val appStrings = remember(settings.languageCode) { stringsForLanguage(settings.languageCode) }

    AccountingBookTheme(
        themeMode = settings.themeMode,
        isGujarati = isGujarati
    ) {
        CompositionLocalProvider(LocalAppStrings provides appStrings) {
            when (val auth = authState) {
                is AuthUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                is AuthUiState.NeedsInitialAdminSetup,
                is AuthUiState.Locked -> {
                    AdminLoginScreen(
                        authState = auth,
                        authError = authError,
                        currentLanguage = settings.languageCode,
                        onLanguageChange = viewModel::setLanguage,
                        onClearError = viewModel::clearAuthError,
                        onSetupAdmin = viewModel::setupAdmin,
                        onLoginWithPassword = viewModel::loginWithPassword,
                        onLoginWithPin = viewModel::loginWithPin,
                        onBiometricSuccess = viewModel::loginWithBiometricSuccess
                    )
                }

                is AuthUiState.Authenticated -> {
                    AuthenticatedShell(
                        admin = auth.admin,
                        viewModel = viewModel,
                        settings = settings,
                        snapshot = snapshot,
                        auditLogs = auditLogs,
                        isBusy = isBusy
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedShell(
    admin: AdminEntity,
    viewModel: AccountingViewModel,
    settings: com.example.data.local.AppSettingsEntity,
    snapshot: com.example.data.repository.AccountingSnapshot,
    auditLogs: List<com.example.data.local.AuditLogEntity>,
    isBusy: Boolean
) {
    val strings = LocalAppStrings.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val tabs = listOf(
        BottomNavTab(Routes.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        BottomNavTab(Routes.PARTIES, strings.navParties, Icons.Filled.Groups, Icons.Outlined.Groups, "nav_parties"),
        BottomNavTab(Routes.BILLS, strings.navBills, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_bills"),
        BottomNavTab(Routes.PAYMENTS, strings.navPayments, Icons.Filled.Payments, Icons.Outlined.Payments, "nav_payments"),
        BottomNavTab(Routes.SETTINGS, strings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
    )
    val topLevelRoutes = remember { setOf(Routes.HOME, Routes.PARTIES, Routes.BILLS, Routes.PAYMENTS, Routes.SETTINGS) }
    val showTopLevelNav = currentRoute in topLevelRoutes

    fun navigateTopLevel(route: String) {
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
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f).fillMaxSize()
                ) {
                    composable(Routes.HOME) {
                        DashboardScreen(
                            snapshot = snapshot,
                            adminUsername = admin.username,
                            currencySymbol = settings.currencySymbol,
                            onScanBill = { navController.navigate(Routes.billEntry(scan = true)) },
                            onManualBill = { navController.navigate(Routes.billEntry(scan = false)) },
                            onNewPayment = { navController.navigate(Routes.paymentEntry()) },
                            onOpenParties = { navigateTopLevel(Routes.PARTIES) },
                            onOpenBills = { navigateTopLevel(Routes.BILLS) },
                            onOpenPayments = { navigateTopLevel(Routes.PAYMENTS) },
                            onOpenReports = { navController.navigate(Routes.REPORTS) },
                            onLockApp = viewModel::lockApp,
                            onEditBill = { billId -> navController.navigate(Routes.billEntry(billId = billId)) },
                            onEditPayment = { paymentId -> navController.navigate(Routes.paymentEntry(paymentId = paymentId)) }
                        )
                    }

                    composable(Routes.PARTIES) {
                        PartiesScreen(
                            partySummaries = snapshot.partySummaries,
                            currencySymbol = settings.currencySymbol,
                            onPartyClick = { partyId -> navController.navigate(Routes.partyDetail(partyId)) },
                            onQuickPayParty = { partyId -> navController.navigate(Routes.paymentEntry(partyId = partyId)) },
                            onSaveParty = { party -> viewModel.saveParty(party) }
                        )
                    }

                    composable(
                        route = Routes.PARTY_DETAIL,
                        arguments = listOf(navArgument("partyId") { type = NavType.LongType })
                    ) { backStack ->
                        val partyId = backStack.arguments?.getLong("partyId") ?: 0L
                        PartyDetailScreen(
                            partyId = partyId,
                            snapshot = snapshot,
                            allAuditLogs = auditLogs,
                            currencySymbol = settings.currencySymbol,
                            onBack = { navController.popBackStack() },
                            onSaveParty = { party -> viewModel.saveParty(party) },
                            onDeleteParty = { party ->
                                viewModel.deleteParty(party) { navController.popBackStack() }
                            },
                            onAddBillForParty = { pid -> navController.navigate(Routes.billEntry(partyId = pid)) },
                            onRecordPaymentForParty = { pid -> navController.navigate(Routes.paymentEntry(partyId = pid)) },
                            onEditBill = { billId -> navController.navigate(Routes.billEntry(billId = billId)) },
                            onEditPayment = { paymentId -> navController.navigate(Routes.paymentEntry(paymentId = paymentId)) }
                        )
                    }

                    composable(Routes.BILLS) {
                        PurchaseBillsScreen(
                            billSummaries = snapshot.billSummaries,
                            currencySymbol = settings.currencySymbol,
                            onScanBill = { navController.navigate(Routes.billEntry(scan = true)) },
                            onManualBill = { navController.navigate(Routes.billEntry(scan = false)) },
                            onBillClick = { billId -> navController.navigate(Routes.billEntry(billId = billId)) }
                        )
                    }

                    composable(
                        route = Routes.BILL_ENTRY,
                        arguments = listOf(
                            navArgument("billId") { type = NavType.LongType; defaultValue = -1L },
                            navArgument("partyId") { type = NavType.LongType; defaultValue = -1L },
                            navArgument("scan") { type = NavType.BoolType; defaultValue = false }
                        )
                    ) { backStack ->
                        val billId = backStack.arguments?.getLong("billId") ?: -1L
                        val partyId = backStack.arguments?.getLong("partyId") ?: -1L
                        val scan = backStack.arguments?.getBoolean("scan") ?: false
                        val existingBill = if (billId > 0L) snapshot.bills.firstOrNull { it.id == billId } else null
                        val billLogs = remember(auditLogs, billId) {
                            auditLogs.filter { it.entityType == "PURCHASE_BILL" && it.entityId == billId }
                        }

                        PurchaseBillEntryScreen(
                            existingBill = existingBill,
                            initialPartyId = partyId.takeIf { it > 0L },
                            startInScanMode = scan,
                            parties = snapshot.parties,
                            billAuditLogs = billLogs,
                            onBack = { navController.popBackStack() },
                            onRunOcr = { file -> viewModel.runOcrOnFile(file) },
                            onQuickAddParty = { party, onCreated -> viewModel.saveParty(party, onCreated) },
                            onSaveBill = { bill, initPaid, initMode ->
                                viewModel.savePurchaseBill(bill, initPaid, initMode) {
                                    navController.popBackStack()
                                }
                            },
                            onDeleteBill = { bill ->
                                viewModel.deletePurchaseBill(bill) { navController.popBackStack() }
                            }
                        )
                    }

                    composable(Routes.PAYMENTS) {
                        PaymentsScreen(
                            payments = snapshot.payments,
                            parties = snapshot.parties,
                            currencySymbol = settings.currencySymbol,
                            onNewPayment = { navController.navigate(Routes.paymentEntry()) },
                            onPaymentClick = { paymentId -> navController.navigate(Routes.paymentEntry(paymentId = paymentId)) }
                        )
                    }

                    composable(
                        route = Routes.PAYMENT_ENTRY,
                        arguments = listOf(
                            navArgument("paymentId") { type = NavType.LongType; defaultValue = -1L },
                            navArgument("partyId") { type = NavType.LongType; defaultValue = -1L }
                        )
                    ) { backStack ->
                        val paymentId = backStack.arguments?.getLong("paymentId") ?: -1L
                        val partyId = backStack.arguments?.getLong("partyId") ?: -1L
                        val existingPayment = if (paymentId > 0L) snapshot.payments.firstOrNull { it.id == paymentId } else null
                        val payLogs = remember(auditLogs, paymentId) {
                            auditLogs.filter { it.entityType == "PAYMENT" && it.entityId == paymentId }
                        }

                        PaymentEntryScreen(
                            existingPayment = existingPayment,
                            initialPartyId = partyId.takeIf { it > 0L },
                            snapshot = snapshot,
                            paymentAuditLogs = payLogs,
                            currencySymbol = settings.currencySymbol,
                            onLoadExistingAllocations = viewModel::loadAllocationsForPayment,
                            onBack = { navController.popBackStack() },
                            onSavePayment = { payment, drafts ->
                                viewModel.savePayment(payment, drafts) {
                                    navController.popBackStack()
                                }
                            },
                            onDeletePayment = { payment ->
                                viewModel.deletePayment(payment) { navController.popBackStack() }
                            }
                        )
                    }

                    composable(Routes.REPORTS) {
                        ReportsScreen(
                            snapshot = snapshot,
                            currencySymbol = settings.currencySymbol,
                            onBack = { navController.popBackStack() },
                            onMessage = viewModel::emitMessage
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            admin = admin,
                            settings = settings,
                            auditLogs = auditLogs,
                            isBusy = isBusy,
                            onOpenReports = { navController.navigate(Routes.REPORTS) },
                            onChangePassword = viewModel::changePassword,
                            onUpdatePin = viewModel::updatePin,
                            onToggleBiometric = viewModel::setBiometricEnabled,
                            onLockApp = viewModel::lockApp,
                            onSetLanguage = viewModel::setLanguage,
                            onSetThemeMode = viewModel::setThemeMode,
                            onExportBackup = viewModel::exportBackup,
                            onRestoreBackup = viewModel::restoreBackup
                        )
                    }
                }
            }
        }
    }
}
