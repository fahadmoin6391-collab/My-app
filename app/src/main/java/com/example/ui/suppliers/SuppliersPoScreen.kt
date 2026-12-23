package com.example.ui.suppliers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessProfile
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderLineItem
import com.example.data.model.PurchaseOrderStatus
import com.example.data.model.Supplier
import com.example.data.model.SupplierPayment
import com.example.data.model.UiState
import com.example.data.model.formatMoney
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.utils.WhatsAppHelper

data class DraftPoPrefill(
    val productId: String,
    val suggestedQty: Long,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuppliersPoScreen(
    suppliersState: UiState<List<Supplier>>,
    purchaseOrdersState: UiState<List<PurchaseOrder>>,
    supplierPaymentsState: UiState<List<SupplierPayment>>,
    productsState: UiState<List<Product>>,
    profile: BusinessProfile?,
    prefillDraftPo: DraftPoPrefill?,
    onClearPrefill: () -> Unit,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onSaveSupplier: (
        existingId: String?,
        name: String,
        phone: String,
        email: String,
        address: String,
        taxId: String,
        payableBalance: Double,
        notes: String,
        onDone: () -> Unit,
    ) -> Unit,
    onDeleteSupplier: (Supplier) -> Unit,
    onRecordSupplierPayment: (Supplier, Double, PaymentMethod, String, Boolean, () -> Unit) -> Unit,
    onSavePurchaseOrder: (
        existingId: String?,
        supplier: Supplier,
        items: List<PurchaseOrderLineItem>,
        status: PurchaseOrderStatus,
        notes: String,
        onDone: () -> Unit,
    ) -> Unit,
    onReceivePurchaseOrder: (
        order: PurchaseOrder,
        receiveQuantities: Map<String, Long>,
        amountPaidNow: Double,
        paymentMethod: PaymentMethod,
        logAsExpense: Boolean,
        onDone: () -> Unit,
    ) -> Unit,
    onDeletePurchaseOrder: (PurchaseOrder) -> Unit,
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val currency = profile?.currencySymbol ?: "₹"
    val suppliers = (suppliersState as? UiState.Success)?.data.orEmpty()
    val purchaseOrders = (purchaseOrdersState as? UiState.Success)?.data.orEmpty()
    val payments = (supplierPaymentsState as? UiState.Success)?.data.orEmpty()
    val products = (productsState as? UiState.Success)?.data.orEmpty()

    var selectedTab by remember { mutableIntStateOf(if (prefillDraftPo != null) 1 else 0) }
    var showSupplierEditor by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var payingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var deletingSupplier by remember { mutableStateOf<Supplier?>(null) }

    var showPoEditor by remember { mutableStateOf(false) }
    var activePrefill by remember { mutableStateOf<DraftPoPrefill?>(null) }
    var receivingPo by remember { mutableStateOf<PurchaseOrder?>(null) }
    var deletingPo by remember { mutableStateOf<PurchaseOrder?>(null) }
    var poFilter by remember { mutableStateOf<PurchaseOrderStatus?>(null) }

    LaunchedEffect(prefillDraftPo) {
        if (prefillDraftPo != null) {
            selectedTab = 1
            activePrefill = prefillDraftPo
            showPoEditor = true
            onClearPrefill()
        }
    }

    val totalPayable = remember(suppliers) { suppliers.sumOf { it.payableBalance } }
    val openPoCount = remember(purchaseOrders) {
        purchaseOrders.count { it.parsedStatus != PurchaseOrderStatus.RECEIVED && it.parsedStatus != PurchaseOrderStatus.CANCELLED }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Suppliers & Purchases",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("suppliers_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) {
                        editingSupplier = null
                        showSupplierEditor = true
                    } else {
                        activePrefill = null
                        showPoEditor = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag(if (selectedTab == 0) "add_supplier_fab" else "add_po_fab"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = if (selectedTab == 0) "Add Supplier" else "Create Purchase Order",
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricKpiCard(
                    label = "Total Payable",
                    value = formatMoney(totalPayable, currency),
                    icon = Icons.Rounded.Payments,
                    containerColor = if (totalPayable > 0.009) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (totalPayable > 0.009) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1.2f),
                )
                MetricKpiCard(
                    label = "Open POs",
                    value = openPoCount.toString(),
                    icon = Icons.Rounded.LocalShipping,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(0.9f),
                )
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Suppliers (${suppliers.size})") },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Orders (${purchaseOrders.size})") },
                )
            }

            if (selectedTab == 0) {
                if (suppliers.isEmpty()) {
                    EmptyStateView(
                        title = "No suppliers added",
                        subtitle = "Save wholesalers and vendors to track purchase orders, restocks, and pending dues.",
                        actionLabel = "Add Supplier",
                        onAction = {
                            editingSupplier = null
                            showSupplierEditor = true
                        },
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(suppliers, key = { it.id }) { supplier ->
                            val lastPayment = payments.firstOrNull { it.supplierId == supplier.id }
                            SupplierCard(
                                supplier = supplier,
                                currency = currency,
                                lastPaymentDate = lastPayment?.formattedDate,
                                onPay = { payingSupplier = supplier },
                                onEdit = {
                                    editingSupplier = supplier
                                    showSupplierEditor = true
                                },
                                onDelete = { deletingSupplier = supplier },
                            )
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = poFilter == null,
                            onClick = { poFilter = null },
                            label = { Text("All") },
                        )
                        PurchaseOrderStatus.entries.forEach { st ->
                            FilterChip(
                                selected = poFilter == st,
                                onClick = { poFilter = st },
                                label = { Text(st.label) },
                            )
                        }
                    }
                    val filteredOrders = remember(purchaseOrders, poFilter) {
                        if (poFilter == null) purchaseOrders else purchaseOrders.filter { it.parsedStatus == poFilter }
                    }
                    if (filteredOrders.isEmpty()) {
                        EmptyStateView(
                            title = if (purchaseOrders.isEmpty()) "No purchase orders yet" else "No matching orders",
                            subtitle = "Create a PO to order stock from a supplier and receive it directly into inventory.",
                            actionLabel = if (suppliers.isNotEmpty()) "Create PO" else "Add Supplier First",
                            onAction = {
                                if (suppliers.isNotEmpty()) {
                                    activePrefill = null
                                    showPoEditor = true
                                } else {
                                    selectedTab = 0
                                    editingSupplier = null
                                    showSupplierEditor = true
                                }
                            },
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(filteredOrders, key = { it.id }) { order ->
                                val supPhone = suppliers.firstOrNull { it.id == order.supplierId }?.phone.orEmpty()
                                PurchaseOrderCard(
                                    order = order,
                                    currency = currency,
                                    onReceive = { receivingPo = order },
                                    onShare = {
                                        WhatsAppHelper.sharePurchaseOrder(context, order, supPhone, profile)
                                    },
                                    onDelete = { deletingPo = order },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSupplierEditor) {
        ModalBottomSheet(
            onDismissRequest = { showSupplierEditor = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            SupplierEditorSheet(
                existing = editingSupplier,
                currency = currency,
                onSave = { name, phone, email, address, taxId, payable, notes ->
                    onSaveSupplier(editingSupplier?.id, name, phone, email, address, taxId, payable, notes) {
                        showSupplierEditor = false
                    }
                },
            )
        }
    }

    payingSupplier?.let { supplier ->
        SupplierPaymentDialog(
            supplier = supplier,
            currency = currency,
            onConfirm = { amount, method, notes, logAsExpense ->
                onRecordSupplierPayment(supplier, amount, method, notes, logAsExpense) {
                    payingSupplier = null
                }
            },
            onDismiss = { payingSupplier = null },
        )
    }

    if (showPoEditor) {
        ModalBottomSheet(
            onDismissRequest = { showPoEditor = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            PurchaseOrderEditorSheet(
                suppliers = suppliers,
                products = products,
                currency = currency,
                prefill = activePrefill,
                onAddSupplierFirst = {
                    showPoEditor = false
                    selectedTab = 0
                    editingSupplier = null
                    showSupplierEditor = true
                },
                onSave = { supplier, items, status, notes ->
                    onSavePurchaseOrder(null, supplier, items, status, notes) {
                        showPoEditor = false
                    }
                },
            )
        }
    }

    receivingPo?.let { order ->
        ReceivePoDialog(
            order = order,
            currency = currency,
            onConfirm = { qtys, paidNow, method, logExpense ->
                onReceivePurchaseOrder(order, qtys, paidNow, method, logExpense) {
                    receivingPo = null
                }
            },
            onDismiss = { receivingPo = null },
        )
    }

    deletingSupplier?.let { sup ->
        ConfirmDeleteDialog(
            title = "Delete supplier?",
            message = "Remove \"${sup.name}\" and its payment logs? Past purchase orders remain saved.",
            onConfirm = {
                onDeleteSupplier(sup)
                deletingSupplier = null
            },
            onDismiss = { deletingSupplier = null },
        )
    }

    deletingPo?.let { po ->
        ConfirmDeleteDialog(
            title = "Delete purchase order?",
            message = "Delete ${po.poNumber}? Already-received stock changes will not be reversed.",
            onConfirm = {
                onDeletePurchaseOrder(po)
                deletingPo = null
            },
            onDismiss = { deletingPo = null },
        )
    }
}

@Composable
private fun SupplierCard(
    supplier: Supplier,
    currency: String,
    lastPaymentDate: String?,
    onPay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val initials = supplier.name.trim().split(Regex("\\s+")).take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "S" }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(supplier.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (supplier.phone.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(supplier.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (!lastPaymentDate.isNullOrBlank()) {
                        Text("Last paid: $lastPaymentDate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${supplier.name}", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${supplier.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column {
                        Text("Purchased", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            formatMoney(supplier.totalPurchased, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                        )
                    }
                    Column {
                        Text("Payable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            formatMoney(supplier.payableBalance, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                            color = if (supplier.payableBalance > 0.009) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                if (supplier.payableBalance > 0.009) {
                    OutlinedButton(
                        onClick = onPay,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Pay Due")
                    }
                }
            }
        }
    }
}

@Composable
private fun PurchaseOrderCard(
    order: PurchaseOrder,
    currency: String,
    onReceive: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val canReceive = order.parsedStatus != PurchaseOrderStatus.RECEIVED && order.parsedStatus != PurchaseOrderStatus.CANCELLED
    val statusColors = when (order.parsedStatus) {
        PurchaseOrderStatus.RECEIVED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        PurchaseOrderStatus.PARTIAL -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        PurchaseOrderStatus.ORDERED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        PurchaseOrderStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        PurchaseOrderStatus.DRAFT -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        order.poNumber,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        "${order.supplierName} • ${order.formattedDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StatusPill(
                    text = order.parsedStatus.label,
                    containerColor = statusColors.first,
                    contentColor = statusColors.second,
                )
            }

            val totalOrdered = order.items.sumOf { it.orderedQty }
            val totalReceived = order.items.sumOf { it.receivedQty }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${order.items.size} item${if (order.items.size == 1) "" else "s"} • Rcvd $totalReceived/$totalOrdered",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    formatMoney(order.totalAmount, currency),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canReceive) {
                    Button(
                        onClick = onReceive,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Receive Stock", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(if (canReceive) 0.9f else 1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp", maxLines = 1)
                }
                IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete PO", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun SupplierEditorSheet(
    existing: Supplier?,
    currency: String,
    onSave: (String, String, String, String, String, Double, String) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var email by remember { mutableStateOf(existing?.email.orEmpty()) }
    var address by remember { mutableStateOf(existing?.address.orEmpty()) }
    var taxId by remember { mutableStateOf(existing?.taxId.orEmpty()) }
    var payableText by remember { mutableStateOf(existing?.payableBalance?.toString() ?: "0") }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (existing == null) "Add Supplier" else "Edit Supplier", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; errorMsg = null },
            label = { Text("Supplier / Wholesaler Name *") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone / WhatsApp") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1.1f),
            )
            OutlinedTextField(
                value = payableText,
                onValueChange = { payableText = it },
                label = { Text("Opening Due ($currency)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.9f),
            )
        }
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Address / Market") },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = taxId,
            onValueChange = { taxId = it },
            label = { Text("GST / Tax ID") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes") },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        if (errorMsg != null) {
            Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                val payable = payableText.toDoubleOrNull() ?: 0.0
                if (name.trim().isEmpty()) {
                    errorMsg = "Enter supplier name."
                } else if (payable < 0.0) {
                    errorMsg = "Opening due cannot be negative."
                } else {
                    onSave(name.trim(), phone, email, address, taxId, payable, notes)
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text(if (existing == null) "Save Supplier" else "Update Supplier")
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PurchaseOrderEditorSheet(
    suppliers: List<Supplier>,
    products: List<Product>,
    currency: String,
    prefill: DraftPoPrefill?,
    onAddSupplierFirst: () -> Unit,
    onSave: (Supplier, List<PurchaseOrderLineItem>, PurchaseOrderStatus, String) -> Unit,
) {
    var selectedSupplier by remember(suppliers) { mutableStateOf(suppliers.firstOrNull()) }
    var supplierExpanded by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(PurchaseOrderStatus.ORDERED) }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val lineItems = remember {
        mutableStateListOf<PurchaseOrderLineItem>().apply {
            if (prefill != null) {
                val p = products.firstOrNull { it.id == prefill.productId }
                if (p != null) {
                    add(
                        PurchaseOrderLineItem(
                            productId = p.id,
                            name = p.name,
                            size = p.size,
                            color = p.color,
                            orderedQty = prefill.suggestedQty.coerceAtLeast(1L),
                            unitCost = p.costPrice,
                        )
                    )
                }
            }
        }
    }

    var productExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Create Purchase Order", style = MaterialTheme.typography.headlineSmall)
        if (suppliers.isEmpty()) {
            Text(
                "Add at least one supplier before creating a purchase order.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onAddSupplierFirst,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Add Supplier Now")
            }
            Spacer(modifier = Modifier.height(14.dp))
            return@Column
        }

        ExposedDropdownMenuBox(
            expanded = supplierExpanded,
            onExpandedChange = { supplierExpanded = it },
        ) {
            OutlinedTextField(
                value = selectedSupplier?.name.orEmpty(),
                onValueChange = {},
                readOnly = true,
                label = { Text("Supplier *") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(supplierExpanded) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(
                expanded = supplierExpanded,
                onDismissRequest = { supplierExpanded = false },
            ) {
                suppliers.forEach { s ->
                    DropdownMenuItem(
                        text = { Text(s.name) },
                        onClick = {
                            selectedSupplier = s
                            supplierExpanded = false
                        },
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(PurchaseOrderStatus.DRAFT, PurchaseOrderStatus.ORDERED).forEach { st ->
                FilterChip(
                    selected = status == st,
                    onClick = { status = st },
                    label = { Text(st.label) },
                )
            }
        }

        // Add product selector
        ExposedDropdownMenuBox(
            expanded = productExpanded,
            onExpandedChange = { productExpanded = it },
        ) {
            OutlinedTextField(
                value = "",
                onValueChange = {},
                readOnly = true,
                placeholder = { Text("+ Add product to PO") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(productExpanded) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(
                expanded = productExpanded,
                onDismissRequest = { productExpanded = false },
            ) {
                products.forEach { p ->
                    DropdownMenuItem(
                        text = { Text("${p.name} (Stock: ${p.stockQty})") },
                        onClick = {
                            val idx = lineItems.indexOfFirst { it.productId == p.id }
                            if (idx >= 0) {
                                val old = lineItems[idx]
                                lineItems[idx] = old.copy(orderedQty = old.orderedQty + 5L)
                            } else {
                                lineItems.add(
                                    PurchaseOrderLineItem(
                                        productId = p.id,
                                        name = p.name,
                                        size = p.size,
                                        color = p.color,
                                        orderedQty = 10L,
                                        unitCost = p.costPrice,
                                    )
                                )
                            }
                            productExpanded = false
                        },
                    )
                }
            }
        }

        if (lineItems.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lineItems.forEachIndexed { idx, line ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    line.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(
                                    onClick = { lineItems.removeAt(idx) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = line.orderedQty.toString(),
                                    onValueChange = { txt ->
                                        val q = txt.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                                        lineItems[idx] = line.copy(orderedQty = q)
                                    },
                                    label = { Text("Qty") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(0.8f),
                                )
                                OutlinedTextField(
                                    value = if (line.unitCost == 0.0) "" else line.unitCost.toString(),
                                    onValueChange = { txt ->
                                        val c = txt.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                        lineItems[idx] = line.copy(unitCost = c)
                                    },
                                    label = { Text("Unit Cost ($currency)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.2f),
                                )
                            }
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("PO Notes (optional)") },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        val grandTotal = lineItems.sumOf { it.lineTotal }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Estimated PO Total", style = MaterialTheme.typography.titleSmall)
            Text(
                formatMoney(grandTotal, currency),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (errorMsg != null) {
            Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = {
                val sup = selectedSupplier
                val validLines = lineItems.filter { it.orderedQty > 0L }
                when {
                    sup == null -> errorMsg = "Select a supplier."
                    validLines.isEmpty() -> errorMsg = "Add at least one product with quantity > 0."
                    else -> onSave(sup, validLines, status, notes)
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text("Save Purchase Order")
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun ReceivePoDialog(
    order: PurchaseOrder,
    currency: String,
    onConfirm: (Map<String, Long>, Double, PaymentMethod, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val qtyMap = remember(order.id) {
        mutableStateMapOf<String, String>().apply {
            order.items.forEach { put(it.productId, it.pendingQty.toString()) }
        }
    }
    var paidNowText by remember { mutableStateOf("0") }
    var method by remember { mutableStateOf(PaymentMethod.UPI) }
    var logExpense by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Receive ${order.poNumber}") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Enter quantities received now. Stock & cost prices will update automatically.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                order.items.filter { it.pendingQty > 0L }.forEach { line ->
                    OutlinedTextField(
                        value = qtyMap[line.productId].orEmpty(),
                        onValueChange = { qtyMap[line.productId] = it },
                        label = { Text("${line.name} (Pending ${line.pendingQty})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = paidNowText,
                    onValueChange = { paidNowText = it },
                    label = { Text("Amount Paid Now ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PaymentMethod.CASH, PaymentMethod.UPI, PaymentMethod.CARD).forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = logExpense, onCheckedChange = { logExpense = it })
                    Text("Log payment in Expenses", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = qtyMap.mapValues { (_, v) -> v.toLongOrNull()?.coerceAtLeast(0L) ?: 0L }
                    val paidNow = paidNowText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onConfirm(parsed, paidNow, method, logExpense)
                },
            ) {
                Text("Update Stock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun SupplierPaymentDialog(
    supplier: Supplier,
    currency: String,
    onConfirm: (Double, PaymentMethod, String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var amountText by remember { mutableStateOf(String.format("%.2f", supplier.payableBalance)) }
    var method by remember { mutableStateOf(PaymentMethod.UPI) }
    var notes by remember { mutableStateOf("") }
    var logExpense by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pay ${supplier.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Payable balance: ${formatMoney(supplier.payableBalance, currency)}", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("Amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PaymentMethod.CASH, PaymentMethod.UPI, PaymentMethod.CARD).forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Reference / Note") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = logExpense, onCheckedChange = { logExpense = it })
                    Text("Log payment in Expenses", style = MaterialTheme.typography.bodySmall)
                }
                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (amt == null || amt <= 0.0) {
                        errorMsg = "Enter a valid amount."
                    } else {
                        onConfirm(amt, method, notes, logExpense)
                    }
                },
            ) {
                Text("Record Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
