package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.DbService
import com.example.data.local.BillStockDatabase
import com.example.data.model.HeldBill
import com.example.data.model.InventoryLog
import com.example.data.model.UiState
import com.example.security.AccessRole
import com.example.security.configureAppCheck
import com.example.ui.billing.BillingScreen
import com.example.ui.customers.CustomersScreen
import com.example.ui.expenses.ExpensesStaffScreen
import com.example.ui.inventory.InventoryScreen
import com.example.ui.invoices.InvoicesScreen
import com.example.ui.reports.ReportsScreen
import com.example.ui.security.OwnerPinPromptDialog
import com.example.ui.security.PinLockScreen
import com.example.ui.settings.StoreSettingsSheet
import com.example.ui.suppliers.DraftPoPrefill
import com.example.ui.suppliers.SuppliersPoScreen
import com.example.ui.theme.BillStockTheme
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.StoreViewModel
import com.example.upi.UpiListenerService
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            BillStockTheme {
                BillStockShell()
            }
        }
    }
}

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    BILLING(R.string.nav_billing, Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale, "nav_billing"),
    INVENTORY(R.string.nav_inventory, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_inventory"),
    CUSTOMERS(R.string.nav_customers, Icons.Rounded.Group, Icons.Outlined.Group, "nav_customers"),
    INVOICES(R.string.nav_invoices, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_invoices"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BillStockShell() {
    val context = LocalContext.current
    val viewModel: StoreViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val database = BillStockDatabase.getInstance(app)
                StoreViewModel(DbService(database))
            }
        },
    )

    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val inventoryLogsState by viewModel.inventoryLogsState.collectAsStateWithLifecycle()
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val invoicesState by viewModel.invoicesState.collectAsStateWithLifecycle()
    val businessProfile by viewModel.businessProfile.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val staffState by viewModel.staffState.collectAsStateWithLifecycle()
    val salaryPaymentsState by viewModel.salaryPaymentsState.collectAsStateWithLifecycle()
    val heldBillsState by viewModel.heldBillsState.collectAsStateWithLifecycle()
    val loyaltyTransactionsState by viewModel.loyaltyTransactionsState.collectAsStateWithLifecycle()
    val suppliersState by viewModel.suppliersState.collectAsStateWithLifecycle()
    val purchaseOrdersState by viewModel.purchaseOrdersState.collectAsStateWithLifecycle()
    val supplierPaymentsState by viewModel.supplierPaymentsState.collectAsStateWithLifecycle()
    val securitySettings by viewModel.securitySettings.collectAsStateWithLifecycle()
    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val aiInsightsState by viewModel.aiInsightsState.collectAsStateWithLifecycle()
    val isPrintingLabels by viewModel.isPrintingLabels.collectAsStateWithLifecycle()
    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val isGeneratingPdf by viewModel.isGeneratingPdf.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.initSecurity(context)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    var lastSnackbarIsUpi by remember { mutableStateOf(false) }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.BILLING) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showStockLogSheet by remember { mutableStateOf(false) }
    var showExpensesStaff by rememberSaveable { mutableStateOf(false) }
    var showReports by rememberSaveable { mutableStateOf(false) }
    var showSuppliers by rememberSaveable { mutableStateOf(false) }
    var prefillDraftPo by remember { mutableStateOf<DraftPoPrefill?>(null) }
    var pendingOwnerGateAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    fun requireOwner(featureName: String, action: () -> Unit) {
        if (activeRole == AccessRole.OWNER || !securitySettings.hasOwnerPin) {
            action()
        } else {
            pendingOwnerGateAction = featureName to action
        }
    }

    BackHandler(enabled = !showExpensesStaff && !showReports && !showSuppliers && currentTab != AppTab.BILLING) {
        currentTab = AppTab.BILLING
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            lastSnackbarIsUpi = false
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(Unit) {
        UpiListenerService.events.collect { event ->
            val roundedAmount = event.amount.roundToLong()
            lastSnackbarIsUpi = true
            snackbarHostState.currentSnackbarData?.dismiss()
            val dismissJob = launch {
                delay(5_000L)
                snackbarHostState.currentSnackbarData?.dismiss()
            }
            try {
                snackbarHostState.showSnackbar(
                    message = "UPI Payment Received: ₹$roundedAmount",
                    duration = SnackbarDuration.Indefinite,
                )
            } finally {
                dismissJob.cancel()
            }
        }
    }

    val lowStockCount = remember(productsState) {
        (productsState as? UiState.Success)?.data?.count { it.lowStockAlert } ?: 0
    }

    if (isLocked && securitySettings.hasOwnerPin) {
        val staffList = (staffState as? UiState.Success)?.data.orEmpty()
        PinLockScreen(
            shopName = businessProfile?.companyName.orEmpty(),
            security = securitySettings,
            staffMembers = staffList,
            onUnlocked = { role, name -> viewModel.unlockSession(role, name) },
        )
        return
    }

    if (showSuppliers) {
        SuppliersPoScreen(
            suppliersState = suppliersState,
            purchaseOrdersState = purchaseOrdersState,
            supplierPaymentsState = supplierPaymentsState,
            productsState = productsState,
            profile = businessProfile,
            prefillDraftPo = prefillDraftPo,
            onClearPrefill = { prefillDraftPo = null },
            snackbarHostState = snackbarHostState,
            onNavigateBack = { showSuppliers = false },
            onSaveSupplier = viewModel::saveSupplier,
            onDeleteSupplier = viewModel::deleteSupplier,
            onRecordSupplierPayment = viewModel::recordSupplierPayment,
            onSavePurchaseOrder = viewModel::savePurchaseOrder,
            onReceivePurchaseOrder = viewModel::receivePurchaseOrder,
            onDeletePurchaseOrder = viewModel::deletePurchaseOrder,
        )
        return
    }

    if (showExpensesStaff) {
        ExpensesStaffScreen(
            expensesState = expensesState,
            staffState = staffState,
            salaryPaymentsState = salaryPaymentsState,
            profile = businessProfile,
            snackbarHostState = snackbarHostState,
            onNavigateBack = { showExpensesStaff = false },
            onSaveExpense = viewModel::saveExpense,
            onDeleteExpense = viewModel::deleteExpense,
            onSaveStaffMember = viewModel::saveStaffMember,
            onRecordSalaryPayment = viewModel::recordSalaryPayment,
            onStartNewMonth = viewModel::startNewMonth,
            onDeleteStaffMember = viewModel::deleteStaffMember,
            onUpdateStaffPinAndRole = viewModel::updateStaffPinAndRole,
        )
        return
    }

    if (showReports) {
        ReportsScreen(
            invoicesState = invoicesState,
            productsState = productsState,
            customersState = customersState,
            expensesState = expensesState,
            profile = businessProfile,
            isGeneratingPdf = isGeneratingPdf,
            snackbarHostState = snackbarHostState,
            onNavigateBack = { showReports = false },
            onShareReportPdf = { summary -> viewModel.generateAndShareReportPdf(context, summary) },
            aiInsightsState = aiInsightsState,
            onGenerateAiInsights = viewModel::generateAiInsights,
            onCreateDraftPo = { rec ->
                if (rec.productId.isNotBlank()) {
                    prefillDraftPo = DraftPoPrefill(productId = rec.productId, suggestedQty = rec.suggestedQty)
                    showReports = false
                    showSuppliers = true
                }
            },
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    if (lastSnackbarIsUpi) {
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            actionColor = MaterialTheme.colorScheme.primaryContainer,
                        )
                    } else {
                        Snackbar(snackbarData = data)
                    }
                }
            },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (currentTab) {
                                AppTab.BILLING -> businessProfile?.companyName?.ifBlank { null }
                                    ?: stringResource(R.string.app_name)
                                AppTab.INVENTORY -> stringResource(R.string.nav_inventory)
                                AppTab.CUSTOMERS -> stringResource(R.string.nav_customers)
                                AppTab.INVOICES -> stringResource(R.string.nav_invoices)
                            },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    actions = {
                        if (currentTab == AppTab.INVENTORY) {
                            IconButton(
                                onClick = { showStockLogSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("stock_history_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = "Stock Movement History",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { requireOwner("Suppliers & POs") { showSuppliers = true } },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("suppliers_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalShipping,
                                contentDescription = "Suppliers & Purchase Orders",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(
                            onClick = { requireOwner("Reports & Profit") { showReports = true } },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("reports_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BarChart,
                                contentDescription = "Reports & Profit",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                        IconButton(
                            onClick = { requireOwner("Expenses & Staff") { showExpensesStaff = true } },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("expenses_staff_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalanceWallet,
                                contentDescription = "Expenses & Staff",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                        if (securitySettings.hasOwnerPin) {
                            IconButton(
                                onClick = { viewModel.lockSession() },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("lock_session_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Lock & switch user",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { requireOwner("Shop Settings") { showSettingsSheet = true } },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("store_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Shop Settings",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        lowStockCount = lowStockCount,
                                        cartCount = cartState.itemCount + cartState.returnCount,
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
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
                if (useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        lowStockCount = lowStockCount,
                                        cartCount = cartState.itemCount + cartState.returnCount,
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        AppTab.BILLING -> BillingScreen(
                            productsState = productsState,
                            customersState = customersState,
                            profile = businessProfile,
                            cartState = cartState,
                            isGeneratingPdf = isGeneratingPdf,
                            onAddToCart = viewModel::addToCart,
                            onUpdateCartQty = viewModel::updateCartQty,
                            onRemoveFromCart = viewModel::removeFromCart,
                            onAddReturnItem = viewModel::addReturnItem,
                            onUpdateReturnQty = viewModel::updateReturnQty,
                            onRemoveReturnItem = viewModel::removeReturnItem,
                            onClearCart = viewModel::clearCart,
                            onSelectCustomer = viewModel::selectCustomer,
                            onUpdateWalkInName = viewModel::updateWalkInName,
                            onUpdateWalkInPhone = viewModel::updateWalkInPhone,
                            onUpdateDiscountType = viewModel::updateDiscountType,
                            onUpdateDiscountValue = viewModel::updateDiscountValue,
                            onUpdatePaymentMethod = viewModel::updatePaymentMethod,
                            onUpdateAmountPaid = viewModel::updateAmountPaid,
                            onUpdateCashPaid = viewModel::updateCashPaid,
                            onUpdateUpiPaid = viewModel::updateUpiPaid,
                            onUpdateNotes = viewModel::updateInvoiceNotes,
                            onCompleteSaleAndPdf = { viewModel.completeSaleAndGeneratePdf(context) },
                            onCompleteSaleAndSharePdf = {
                                viewModel.completeSaleAndGeneratePdf(context) { invoice, pdfFile ->
                                    if (pdfFile != null) {
                                        com.example.pdf.PdfService.shareInvoicePdf(
                                            context = context,
                                            pdfFile = pdfFile,
                                            invoiceNumber = invoice.invoiceNumber,
                                        )
                                    }
                                }
                            },
                            onCompleteSaleAndShareCashMemo = {
                                viewModel.completeSaleAndShareCashMemo(context)
                            },
                            onFinalizeAndPrintBill = {
                                viewModel.finalizeAndPrintBill(context)
                            },
                            onShareInvoicePdf = { inv -> viewModel.generateAndSharePdf(context, inv) },
                            onShareCashMemo = { inv -> viewModel.generateAndShareCashMemo(context, inv) },
                            onPrintCashMemo = { inv -> viewModel.printCashMemo(context, inv) },
                            onOpenInvoicePdf = { inv -> viewModel.generateAndOpenPdf(context, inv) },
                            onExportInvoicePdf = { inv, uri ->
                                viewModel.exportPdfToDestination(context, inv, uri)
                            },
                            onDismissLastInvoice = viewModel::dismissLastInvoiceBanner,
                            onNavigateToInventory = { currentTab = AppTab.INVENTORY },
                            activeRole = activeRole,
                            heldBills = (heldBillsState as? UiState.Success)?.data.orEmpty(),
                            onHoldBill = { viewModel.holdCurrentBill() },
                            onResumeHeldBill = { bill: HeldBill, products, customers ->
                                viewModel.resumeHeldBill(bill, products, customers)
                            },
                            onDeleteHeldBill = viewModel::deleteHeldBill,
                            onToggleRedeemPoints = viewModel::toggleRedeemPoints,
                            onScanBarcode = viewModel::handleScannedBarcodeForBilling,
                        )

                        AppTab.INVENTORY -> InventoryScreen(
                            productsState = productsState,
                            profile = businessProfile,
                            onSaveProduct = viewModel::saveProduct,
                            onAdjustStock = viewModel::adjustStock,
                            onDeleteProduct = viewModel::deleteProduct,
                            isPrintingLabels = isPrintingLabels,
                            onPrintLabels = { items, onDone ->
                                viewModel.printBarcodeLabels(context, items, onDone)
                            },
                        )

                        AppTab.CUSTOMERS -> CustomersScreen(
                            customersState = customersState,
                            invoicesState = invoicesState,
                            profile = businessProfile,
                            onSaveCustomer = viewModel::saveCustomer,
                            onSettleDue = viewModel::settleCustomerDue,
                            onDeleteCustomer = viewModel::deleteCustomer,
                            onShareInvoicePdf = { inv -> viewModel.generateAndSharePdf(context, inv) },
                            loyaltyTransactionsState = loyaltyTransactionsState,
                        )

                        AppTab.INVOICES -> InvoicesScreen(
                            invoicesState = invoicesState,
                            profile = businessProfile,
                            isGeneratingPdf = isGeneratingPdf,
                            onSharePdf = { inv -> viewModel.generateAndSharePdf(context, inv) },
                            onShareCashMemo = { inv -> viewModel.generateAndShareCashMemo(context, inv) },
                            onOpenPdf = { inv -> viewModel.generateAndOpenPdf(context, inv) },
                            onExportPdf = { inv, uri -> viewModel.exportPdfToDestination(context, inv, uri) },
                            onRecordPayment = viewModel::recordInvoicePayment,
                            onDeleteInvoice = viewModel::deleteInvoice,
                            onNavigateToBilling = { currentTab = AppTab.BILLING },
                        )
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            StoreSettingsSheet(
                profile = businessProfile,
                onSave = { company, owner, phone, email, address, taxId, currency, prefix, taxRate, footer ->
                    viewModel.saveBusinessProfile(
                        context = context,
                        companyName = company,
                        ownerName = owner,
                        phone = phone,
                        email = email,
                        address = address,
                        taxId = taxId,
                        currencySymbol = currency,
                        invoicePrefix = prefix,
                        defaultTaxRate = taxRate,
                        footerNote = footer,
                    ) { showSettingsSheet = false }
                },
                securitySettings = securitySettings,
                onSetOwnerPin = { pin -> viewModel.setOwnerPin(context, pin) },
                onToggleLockEnabled = { enabled -> viewModel.setLockEnabled(context, enabled) },
                onClearOwnerPin = { viewModel.clearOwnerPin(context) },
                onLockNow = {
                    showSettingsSheet = false
                    viewModel.lockSession()
                },
                onSaveLoyaltyConfig = { enabled, spendPerPoint, pointValue, maxRedeem ->
                    viewModel.saveLoyaltyConfig(context, enabled, spendPerPoint, pointValue, maxRedeem)
                },
            )
        }
    }

    pendingOwnerGateAction?.let { (featureName, action) ->
        OwnerPinPromptDialog(
            featureName = featureName,
            security = securitySettings,
            onAuthorized = {
                pendingOwnerGateAction = null
                action()
            },
            onDismiss = { pendingOwnerGateAction = null },
        )
    }

    if (showStockLogSheet) {
        val logs = (inventoryLogsState as? UiState.Success)?.data.orEmpty()
        ModalBottomSheet(
            onDismissRequest = { showStockLogSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            StockMovementHistorySheet(logs = logs)
        }
    }
}

@Composable
private fun StockMovementHistorySheet(logs: List<InventoryLog>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = "Stock Movement History",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = "Every opening balance, restock, adjustment, and sale logged in SQLite.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (logs.isEmpty()) {
            Text(
                text = "No stock movements recorded yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
            ) {
                items(logs, key = { it.id }) { log ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = log.productName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${log.parsedType.label} • ${log.referenceNote} • ${log.formattedDate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (log.deltaQty >= 0) "+${log.deltaQty}" else log.deltaQty.toString(),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (log.deltaQty >= 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                )
                                Text(
                                    text = "Bal ${log.resultingQty}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun TabIconWithBadge(
    tab: AppTab,
    selected: Boolean,
    lowStockCount: Int,
    cartCount: Long,
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    when {
        tab == AppTab.BILLING && cartCount > 0L -> {
            BadgedBox(badge = { Badge { Text(cartCount.toString()) } }) {
                Icon(icon, contentDescription = null)
            }
        }
        tab == AppTab.INVENTORY && lowStockCount > 0 -> {
            BadgedBox(badge = { Badge { Text(lowStockCount.toString()) } }) {
                Icon(icon, contentDescription = null)
            }
        }
        else -> Icon(icon, contentDescription = null)
    }
}
