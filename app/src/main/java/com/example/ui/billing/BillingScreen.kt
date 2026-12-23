package com.example.ui.billing

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AssignmentReturn
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Loyalty
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.Customer
import com.example.data.model.DiscountType
import com.example.data.model.HeldBill
import com.example.data.model.Invoice
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.data.model.formatMoney
import com.example.security.AccessRole
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.QuantityStepper
import com.example.ui.components.SearchFilterField
import com.example.ui.components.StatusPill
import com.example.ui.scanner.BarcodeScannerDialog
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.BillingCartState
import kotlin.math.abs
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingScreen(
    productsState: UiState<List<Product>>,
    customersState: UiState<List<Customer>>,
    profile: BusinessProfile?,
    cartState: BillingCartState,
    isGeneratingPdf: Boolean,
    onAddToCart: (Product) -> Unit,
    onUpdateCartQty: (String, Long) -> Unit,
    onRemoveFromCart: (String) -> Unit,
    onAddReturnItem: (Product) -> Unit,
    onUpdateReturnQty: (String, Long) -> Unit,
    onRemoveReturnItem: (String) -> Unit,
    onClearCart: () -> Unit,
    onSelectCustomer: (Customer?) -> Unit,
    onUpdateWalkInName: (String) -> Unit,
    onUpdateWalkInPhone: (String) -> Unit,
    onUpdateDiscountType: (DiscountType) -> Unit,
    onUpdateDiscountValue: (String) -> Unit,
    onUpdatePaymentMethod: (PaymentMethod) -> Unit,
    onUpdateAmountPaid: (String) -> Unit,
    onUpdateCashPaid: (String) -> Unit,
    onUpdateUpiPaid: (String) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onCompleteSaleAndPdf: () -> Unit,
    onCompleteSaleAndSharePdf: () -> Unit,
    onCompleteSaleAndShareCashMemo: () -> Unit,
    onFinalizeAndPrintBill: () -> Unit,
    onShareInvoicePdf: (Invoice) -> Unit,
    onShareCashMemo: (Invoice) -> Unit,
    onPrintCashMemo: (Invoice) -> Unit,
    onOpenInvoicePdf: (Invoice) -> Unit,
    onExportInvoicePdf: (Invoice, android.net.Uri) -> Unit,
    onDismissLastInvoice: () -> Unit,
    onNavigateToInventory: () -> Unit,
    activeRole: AccessRole = AccessRole.OWNER,
    heldBills: List<HeldBill> = emptyList(),
    onHoldBill: () -> Unit = {},
    onResumeHeldBill: (HeldBill, List<Product>, List<Customer>) -> Unit = { _, _, _ -> },
    onDeleteHeldBill: (HeldBill) -> Unit = {},
    onToggleRedeemPoints: (Boolean) -> Unit = {},
    onScanBarcode: (String, List<Product>) -> Boolean = { _, _ -> false },
) {
    val currency = profile?.currencySymbol ?: "$"
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCheckoutSheet by remember { mutableStateOf(false) }
    var pendingSaveInvoice by remember { mutableStateOf<Invoice?>(null) }
    var showScannerDialog by remember { mutableStateOf(false) }
    var showHeldBillsSheet by remember { mutableStateOf(false) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        val target = pendingSaveInvoice
        if (uri != null && target != null) {
            onExportInvoicePdf(target, uri)
        }
        pendingSaveInvoice = null
    }

    val allProducts = (productsState as? UiState.Success)?.data.orEmpty()
    val allCustomers = (customersState as? UiState.Success)?.data.orEmpty()
    val categories = remember(allProducts) {
        listOf("All") + allProducts.map { it.category }.distinct().sorted()
    }
    val filteredProducts = remember(allProducts, searchQuery, selectedCategory) {
        allProducts.filter { p ->
            val matchCat = selectedCategory == "All" || p.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.barcode.lowercase().contains(q) ||
                p.size.lowercase().contains(q) ||
                p.color.lowercase().contains(q)
            matchCat && matchQuery
        }
    }
    val cartMap = remember(cartState.items) { cartState.items.associateBy { it.product.id } }
    val returnMap = remember(cartState.returnedItems) { cartState.returnedItems.associateBy { it.product.id } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 820.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Left / Main POS Product Catalog
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top Live Profit Status Bar (Sale + Discount + Exchange Adjusted) — hidden from Cashiers
                    AnimatedVisibility(
                        visible = activeRole == AccessRole.OWNER && (cartState.items.isNotEmpty() || cartState.returnedItems.isNotEmpty()),
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut(),
                    ) {
                        LiveProfitStatusBar(
                            cartState = cartState,
                            currency = currency,
                        )
                    }

                    // Generated Invoice Success & PDF Action Card
                    AnimatedVisibility(
                        visible = cartState.lastGeneratedInvoice != null,
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut(),
                    ) {
                        cartState.lastGeneratedInvoice?.let { inv ->
                            LastInvoicePdfBanner(
                                invoice = inv,
                                currency = currency,
                                isGeneratingPdf = isGeneratingPdf,
                                onSharePdf = { onShareInvoicePdf(inv) },
                                onShareCashMemo = { onShareCashMemo(inv) },
                                onPrintCashMemo = { onPrintCashMemo(inv) },
                                onOpenPdf = { onOpenInvoicePdf(inv) },
                                onSavePdf = {
                                    pendingSaveInvoice = inv
                                    savePdfLauncher.launch("${inv.invoiceNumber}.pdf")
                                },
                                onDismiss = onDismissLastInvoice,
                            )
                        }
                    }

                    // Search + Categories
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SearchFilterField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = "Search name, SKU, or barcode",
                                testTag = "billing_search_input",
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showScannerDialog = true }
                                    .testTag("billing_scan_barcode_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCodeScanner,
                                        contentDescription = "Scan barcode to add to bill",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            if (heldBills.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { showHeldBillsSheet = true }
                                        .testTag("open_held_bills_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PauseCircleOutline,
                                            contentDescription = "Held bills",
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "${heldBills.size}",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                        }
                        if (categories.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                categories.forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        label = { Text(cat, maxLines = 1) },
                                    )
                                }
                            }
                        }
                    }

                    when (productsState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                        is UiState.Error -> {
                            EmptyStateView(
                                title = "Unable to load products",
                                subtitle = productsState.message,
                            )
                        }
                        is UiState.Success -> {
                            if (allProducts.isEmpty()) {
                                EmptyStateView(
                                    title = "No products yet",
                                    subtitle = "Add your inventory items first so you can ring up bills and generate branded PDF invoices.",
                                    actionLabel = "Go to Inventory",
                                    onAction = onNavigateToInventory,
                                    actionTestTag = "billing_go_inventory_button",
                                )
                            } else if (filteredProducts.isEmpty()) {
                                EmptyStateView(
                                    title = "No matching items",
                                    subtitle = "Try another keyword or clear your category filter.",
                                )
                            } else {
                                val hasBillEntries = cartState.items.isNotEmpty() || cartState.returnedItems.isNotEmpty()
                                val bottomPadding = if (!isWideScreen && hasBillEntries) 112.dp else 20.dp
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 164.dp),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 4.dp,
                                        bottom = bottomPadding,
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(filteredProducts, key = { it.id }) { product ->
                                        PosProductCard(
                                            product = product,
                                            currency = currency,
                                            qtyInCart = cartMap[product.id]?.qty ?: 0L,
                                            returnQty = returnMap[product.id]?.qty ?: 0L,
                                            onAdd = { onAddToCart(product) },
                                            onUpdateQty = { qty -> onUpdateCartQty(product.id, qty) },
                                            onAddReturn = { onAddReturnItem(product) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Phone Floating Cart Checkout Bar
                if (!isWideScreen) {
                    val hasEntries = cartState.items.isNotEmpty() || cartState.returnedItems.isNotEmpty()
                    val isRefund = cartState.netPayable < -0.009
                    val barContainerColor = if (isRefund) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    val barContentColor = if (isRefund) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = hasEntries,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = barContainerColor,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCheckoutSheet = true }
                                .testTag("open_checkout_bar"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(barContentColor.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = (cartState.itemCount + cartState.returnCount).toString(),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = barContentColor,
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = formatMoney(abs(cartState.netPayable), currency),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = barContentColor,
                                        )
                                        Text(
                                            text = when {
                                                isRefund -> "Refund due • Tap to bill & PDF"
                                                cartState.returnTotal > 0.009 -> "Net payable • -${formatMoney(cartState.returnTotal, currency)} ret"
                                                else -> "Incl. tax • Tap to bill & PDF"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = barContentColor.copy(alpha = 0.88f),
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        tint = barContentColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (isRefund) "Refund" else "Bill & PDF",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = barContentColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Expanded Tablet Side Cart Panel
            if (isWideScreen) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .width(380.dp)
                        .fillMaxHeight(),
                ) {
                    CheckoutPanelContent(
                        cartState = cartState,
                        customers = allCustomers,
                        currency = currency,
                        isGeneratingPdf = isGeneratingPdf,
                        onUpdateQty = onUpdateCartQty,
                        onRemoveItem = onRemoveFromCart,
                        onUpdateReturnQty = onUpdateReturnQty,
                        onRemoveReturnItem = onRemoveReturnItem,
                        onClearCart = onClearCart,
                        onSelectCustomer = onSelectCustomer,
                        onUpdateWalkInName = onUpdateWalkInName,
                        onUpdateWalkInPhone = onUpdateWalkInPhone,
                        onUpdateDiscountType = onUpdateDiscountType,
                        onUpdateDiscountValue = onUpdateDiscountValue,
                        onUpdatePaymentMethod = onUpdatePaymentMethod,
                        onUpdateAmountPaid = onUpdateAmountPaid,
                        onUpdateCashPaid = onUpdateCashPaid,
                        onUpdateUpiPaid = onUpdateUpiPaid,
                        onUpdateNotes = onUpdateNotes,
                        onToggleRedeemPoints = onToggleRedeemPoints,
                        onHoldBill = onHoldBill,
                        onCompleteSaleAndPdf = onCompleteSaleAndPdf,
                        onCompleteSaleAndSharePdf = onCompleteSaleAndSharePdf,
                        onCompleteSaleAndShareCashMemo = onCompleteSaleAndShareCashMemo,
                        onFinalizeAndPrintBill = onFinalizeAndPrintBill,
                        onShareLastInvoice = {
                            cartState.lastGeneratedInvoice?.let(onShareInvoicePdf)
                        },
                    )
                }
            }
        }
    }

    if (showCheckoutSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCheckoutSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            CheckoutPanelContent(
                cartState = cartState,
                customers = allCustomers,
                currency = currency,
                isGeneratingPdf = isGeneratingPdf,
                onUpdateQty = onUpdateCartQty,
                onRemoveItem = onRemoveFromCart,
                onUpdateReturnQty = onUpdateReturnQty,
                onRemoveReturnItem = onRemoveReturnItem,
                onClearCart = {
                    onClearCart()
                    showCheckoutSheet = false
                },
                onSelectCustomer = onSelectCustomer,
                onUpdateWalkInName = onUpdateWalkInName,
                onUpdateWalkInPhone = onUpdateWalkInPhone,
                onUpdateDiscountType = onUpdateDiscountType,
                onUpdateDiscountValue = onUpdateDiscountValue,
                onUpdatePaymentMethod = onUpdatePaymentMethod,
                onUpdateAmountPaid = onUpdateAmountPaid,
                onUpdateCashPaid = onUpdateCashPaid,
                onUpdateUpiPaid = onUpdateUpiPaid,
                onUpdateNotes = onUpdateNotes,
                onToggleRedeemPoints = onToggleRedeemPoints,
                onHoldBill = {
                    onHoldBill()
                    showCheckoutSheet = false
                },
                onCompleteSaleAndPdf = {
                    onCompleteSaleAndPdf()
                    showCheckoutSheet = false
                },
                onCompleteSaleAndSharePdf = {
                    onCompleteSaleAndSharePdf()
                    showCheckoutSheet = false
                },
                onCompleteSaleAndShareCashMemo = {
                    onCompleteSaleAndShareCashMemo()
                    showCheckoutSheet = false
                },
                onFinalizeAndPrintBill = {
                    onFinalizeAndPrintBill()
                    showCheckoutSheet = false
                },
                onShareLastInvoice = {
                    cartState.lastGeneratedInvoice?.let(onShareInvoicePdf)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
            )
        }
    }

    if (showScannerDialog) {
        BarcodeScannerDialog(
            title = "Scan to Add to Bill",
            subtitle = "Point camera at product barcode to add it straight to cart",
            continuous = true,
            onBarcodeScanned = { code ->
                onScanBarcode(code, allProducts)
            },
            onDismiss = { showScannerDialog = false },
        )
    }

    if (showHeldBillsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHeldBillsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            HeldBillsSheet(
                heldBills = heldBills,
                currency = currency,
                onResume = { bill ->
                    onResumeHeldBill(bill, allProducts, allCustomers)
                    showHeldBillsSheet = false
                },
                onDelete = onDeleteHeldBill,
            )
        }
    }
}

@Composable
private fun LastInvoicePdfBanner(
    invoice: Invoice,
    currency: String,
    isGeneratingPdf: Boolean,
    onSharePdf: () -> Unit,
    onShareCashMemo: () -> Unit,
    onPrintCashMemo: () -> Unit,
    onOpenPdf: () -> Unit,
    onSavePdf: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = "Invoice ${invoice.invoiceNumber} Ready",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        val retNote = if (invoice.returnAmount > 0.009) {
                            " • Ret -${formatMoney(invoice.returnAmount, currency)}"
                        } else {
                            ""
                        }
                        Text(
                            text = "${invoice.customerName} • ${formatMoney(invoice.grandTotal, currency)}$retNote",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss invoice banner",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onSharePdf,
                    enabled = !isGeneratingPdf,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("billing_share_pdf_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share PDF", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onShareCashMemo,
                    enabled = !isGeneratingPdf,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("billing_share_cash_memo_button"),
                ) {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cash Memo", maxLines = 1)
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onOpenPdf,
                    enabled = !isGeneratingPdf,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("billing_open_pdf_button"),
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview PDF", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onSavePdf,
                    enabled = !isGeneratingPdf,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("billing_save_pdf_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Copy", maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = onPrintCashMemo,
                enabled = !isGeneratingPdf,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("billing_print_cash_memo_button"),
            ) {
                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Print Cash Memo", maxLines = 1)
            }
        }
    }
}

@Composable
private fun PosProductCard(
    product: Product,
    currency: String,
    qtyInCart: Long,
    returnQty: Long,
    onAdd: () -> Unit,
    onUpdateQty: (Long) -> Unit,
    onAddReturn: () -> Unit,
) {
    val inStock = product.stockQty > 0L
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (qtyInCart > 0L || returnQty > 0L) 1.5.dp else 1.dp,
            color = when {
                qtyInCart > 0L -> MaterialTheme.colorScheme.primary
                returnQty > 0L -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
        shadowElevation = if (qtyInCart > 0L || returnQty > 0L) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = inStock, onClick = onAdd)
            .testTag("pos_product_card_${product.id}"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    text = if (product.outOfStock) "Out" else "${product.stockQty} ${product.unit}",
                    containerColor = when {
                        product.outOfStock -> MaterialTheme.colorScheme.errorContainer
                        product.lowStockAlert -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = when {
                        product.outOfStock -> MaterialTheme.colorScheme.onErrorContainer
                        product.lowStockAlert -> MaterialTheme.colorScheme.onSecondaryContainer
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    },
                )
                if (returnQty > 0L) {
                    StatusPill(
                        text = "Ret $returnQty",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                } else if (product.taxRate > 0.0) {
                    Text(
                        text = "${if (product.taxRate % 1.0 == 0.0) product.taxRate.toInt() else product.taxRate}% tax",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                ProductThumbnail(
                    imagePath = product.imagePath,
                    contentDescription = "${product.name} thumbnail",
                    size = 52.dp,
                    cornerRadius = 8.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = product.sku.ifBlank { product.category },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (product.size.isNotBlank() || product.color.isNotBlank()) {
                        val parts = buildList {
                            if (product.size.isNotBlank()) add(product.size)
                            if (product.color.isNotBlank()) add(product.color)
                        }
                        Text(
                            text = parts.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Text(
                text = formatMoney(product.sellPrice, currency),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.primary,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (qtyInCart > 0L) {
                    QuantityStepper(
                        qty = qtyInCart,
                        onDecrement = { onUpdateQty(qtyInCart - 1L) },
                        onIncrement = { onUpdateQty(qtyInCart + 1L) },
                        incrementEnabled = qtyInCart < product.stockQty,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedButton(
                        onClick = onAdd,
                        enabled = inStock,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pos_add_button_${product.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (inStock) "Add" else "Sold Out",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                TextButton(
                    onClick = onAddReturn,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pos_return_button_${product.id}"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.AssignmentReturn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (returnQty > 0L) "Return ($returnQty)" else "Return",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CheckoutPanelContent(
    cartState: BillingCartState,
    customers: List<Customer>,
    currency: String,
    isGeneratingPdf: Boolean,
    onUpdateQty: (String, Long) -> Unit,
    onRemoveItem: (String) -> Unit,
    onUpdateReturnQty: (String, Long) -> Unit,
    onRemoveReturnItem: (String) -> Unit,
    onClearCart: () -> Unit,
    onSelectCustomer: (Customer?) -> Unit,
    onUpdateWalkInName: (String) -> Unit,
    onUpdateWalkInPhone: (String) -> Unit,
    onUpdateDiscountType: (DiscountType) -> Unit,
    onUpdateDiscountValue: (String) -> Unit,
    onUpdatePaymentMethod: (PaymentMethod) -> Unit,
    onUpdateAmountPaid: (String) -> Unit,
    onUpdateCashPaid: (String) -> Unit,
    onUpdateUpiPaid: (String) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onToggleRedeemPoints: (Boolean) -> Unit,
    onHoldBill: () -> Unit,
    onCompleteSaleAndPdf: () -> Unit,
    onCompleteSaleAndSharePdf: () -> Unit,
    onCompleteSaleAndShareCashMemo: () -> Unit,
    onFinalizeAndPrintBill: () -> Unit,
    onShareLastInvoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var customerMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (cartState.returnCount > 0L) {
                        "Bill (${cartState.itemCount}) • Ret (${cartState.returnCount})"
                    } else {
                        "Current Bill (${cartState.itemCount})"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            if (cartState.items.isNotEmpty() || cartState.returnedItems.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onHoldBill,
                        modifier = Modifier.testTag("hold_bill_button"),
                    ) {
                        Icon(Icons.Rounded.PauseCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hold")
                    }
                    TextButton(onClick = onClearCart) {
                        Text("Clear", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (cartState.items.isEmpty() && cartState.returnedItems.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingBag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = "Your cart is empty",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Tap any product to build an invoice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (cartState.lastGeneratedInvoice != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onShareLastInvoice,
                            enabled = !isGeneratingPdf,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share ${cartState.lastGeneratedInvoice.invoiceNumber}")
                        }
                    }
                }
            }
            return@Column
        }

        // Customer Selector
        Box {
            OutlinedTextField(
                value = cartState.selectedCustomer?.name ?: "Walk-in Customer",
                onValueChange = {},
                readOnly = true,
                label = { Text("Bill To Customer") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                trailingIcon = {
                    TextButton(onClick = { customerMenuExpanded = true }) {
                        Text("Change")
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { customerMenuExpanded = true }
                    .testTag("checkout_customer_picker"),
            )
            DropdownMenu(
                expanded = customerMenuExpanded,
                onDismissRequest = { customerMenuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Walk-in Customer") },
                    onClick = {
                        onSelectCustomer(null)
                        customerMenuExpanded = false
                    },
                )
                customers.forEach { customer ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(customer.name, fontWeight = FontWeight.SemiBold)
                                if (customer.phone.isNotBlank()) {
                                    Text(
                                        customer.phone,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        onClick = {
                            onSelectCustomer(customer)
                            customerMenuExpanded = false
                        },
                    )
                }
            }
        }

        if (cartState.selectedCustomer == null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cartState.walkInName,
                    onValueChange = onUpdateWalkInName,
                    label = { Text("Customer name on invoice (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("checkout_walkin_name_input"),
                )
                OutlinedTextField(
                    value = cartState.walkInPhone,
                    onValueChange = onUpdateWalkInPhone,
                    label = { Text("Phone (saves as Loyal Customer)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("checkout_walkin_phone_input"),
                )
            }
        } else {
            val cust = cartState.selectedCustomer
            if (cartState.loyaltyConfig.loyaltyEnabled && cust.loyaltyPoints > 0L) {
                val maxPts = cartState.maxRedeemablePoints
                val estOff = (maxPts * cartState.loyaltyConfig.pointValue)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Loyalty,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column {
                                Text(
                                    text = "${cust.loyaltyPoints} loyalty pts available",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = if (maxPts > 0L) "Redeem $maxPts pts (-${formatMoney(estOff, currency)})" else "Add items to redeem points",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = cartState.redeemPointsEnabled && maxPts > 0L,
                            onCheckedChange = onToggleRedeemPoints,
                            enabled = maxPts > 0L,
                            modifier = Modifier.testTag("redeem_loyalty_switch"),
                        )
                    }
                }
            }
        }

        // Line Items
        if (cartState.items.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cartState.items.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.product.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${formatMoney(item.product.sellPrice, currency)} × ${item.qty} = ${formatMoney(item.lineTotal, currency)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            QuantityStepper(
                                qty = item.qty,
                                onDecrement = { onUpdateQty(item.product.id, item.qty - 1L) },
                                onIncrement = { onUpdateQty(item.product.id, item.qty + 1L) },
                                incrementEnabled = item.qty < item.product.stockQty,
                            )
                            IconButton(
                                onClick = { onRemoveItem(item.product.id) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove ${item.product.name}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Returned / Exchange Items
        if (cartState.returnedItems.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("returned_items_section"),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.AssignmentReturn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Returned Items (${cartState.returnCount})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Text(
                            text = "-${formatMoney(cartState.returnTotal, currency)}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    cartState.returnedItems.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.product.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${formatMoney(item.product.sellPrice, currency)} × ${item.qty} = -${formatMoney(item.lineTotal, currency)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                QuantityStepper(
                                    qty = item.qty,
                                    onDecrement = { onUpdateReturnQty(item.product.id, item.qty - 1L) },
                                    onIncrement = { onUpdateReturnQty(item.product.id, item.qty + 1L) },
                                    incrementEnabled = true,
                                )
                                IconButton(
                                    onClick = { onRemoveReturnItem(item.product.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove returned ${item.product.name}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Discount Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = cartState.discountValueText,
                onValueChange = onUpdateDiscountValue,
                label = {
                    Text(if (cartState.discountType == DiscountType.PERCENT) "Discount %" else "Discount ($currency)")
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            SingleChoiceSegmentedButtonRow {
                DiscountType.entries.forEachIndexed { idx, type ->
                    SegmentedButton(
                        selected = cartState.discountType == type,
                        onClick = { onUpdateDiscountType(type) },
                        shape = SegmentedButtonDefaults.itemShape(idx, DiscountType.entries.size),
                    ) {
                        Text(type.label)
                    }
                }
            }
        }

        // Payment Method
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Payment Method",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(
                        selected = cartState.paymentMethod == method,
                        onClick = { onUpdatePaymentMethod(method) },
                        label = { Text(method.label) },
                    )
                }
            }
        }

        // Amount Paid (Split / Credit supports Cash Paid + UPI Paid + Balance/Udhaar)
        val totals = cartState.totals
        if (cartState.paymentMethod == PaymentMethod.SPLIT || cartState.paymentMethod == PaymentMethod.CREDIT) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = cartState.cashPaidText,
                    onValueChange = onUpdateCashPaid,
                    label = { Text("Cash Paid ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("checkout_cash_paid_input"),
                )
                OutlinedTextField(
                    value = cartState.upiPaidText,
                    onValueChange = onUpdateUpiPaid,
                    label = { Text("UPI Paid ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("checkout_upi_paid_input"),
                )
            }
        } else {
            OutlinedTextField(
                value = if (cartState.amountPaidManuallyEdited) {
                    cartState.amountPaidText
                } else {
                    String.format("%.2f", cartState.resolvedAmountPaid)
                },
                onValueChange = onUpdateAmountPaid,
                label = { Text("Amount Paid ($currency)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        OutlinedTextField(
            value = cartState.notes,
            onValueChange = onUpdateNotes,
            label = { Text("Invoice Notes / Terms (optional)") },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        // Live Breakdown
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SummaryLine("Subtotal", formatMoney(totals.subtotal, currency))
                if (totals.discountAmount > 0.0) {
                    SummaryLine("Discount", "-${formatMoney(totals.discountAmount, currency)}")
                }
                SummaryLine("Tax / GST", formatMoney(totals.taxAmount, currency))
                if (totals.returnAmount > 0.009) {
                    SummaryLine(
                        "Return Amount",
                        "-${formatMoney(totals.returnAmount, currency)}",
                        valueColor = MaterialTheme.colorScheme.error,
                    )
                }
                if (totals.loyaltyDiscount > 0.009) {
                    SummaryLine(
                        "Loyalty (${cartState.appliedRedeemedPoints} pts)",
                        "-${formatMoney(totals.loyaltyDiscount, currency)}",
                        valueColor = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                val isRefundDue = totals.netPayable < -0.009
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isRefundDue) "Refund Due" else "Net Payable",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isRefundDue) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                    )
                    Text(
                        text = formatMoney(abs(totals.netPayable), currency),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (isRefundDue) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
                if (!isRefundDue) {
                    if (cartState.resolvedCashPaid > 0.009) {
                        SummaryLine("Cash Paid", formatMoney(cartState.resolvedCashPaid, currency))
                    }
                    if (cartState.resolvedUpiPaid > 0.009) {
                        SummaryLine("UPI Paid", formatMoney(cartState.resolvedUpiPaid, currency))
                    }
                    if (cartState.balanceDue > 0.009) {
                        SummaryLine(
                            "Balance / Udhaar",
                            formatMoney(cartState.balanceDue, currency),
                            valueColor = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        // Primary CTAs: Generate PDF & Instant Share PDF
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onFinalizeAndPrintBill,
                enabled = !cartState.isSubmitting && !isGeneratingPdf,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("finalize_and_print_bill_button"),
            ) {
                if (cartState.isSubmitting || isGeneratingPdf) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Preparing Cash Memo…")
                } else {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Finalize & Print Cash Memo",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
            OutlinedButton(
                onClick = onCompleteSaleAndSharePdf,
                enabled = !cartState.isSubmitting && !isGeneratingPdf,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("generate_and_share_pdf_button"),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Generate & Share PDF Invoice",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onCompleteSaleAndShareCashMemo,
                    enabled = !cartState.isSubmitting && !isGeneratingPdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("generate_and_share_cash_memo_button"),
                ) {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Cash Memo",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
                OutlinedButton(
                    onClick = onCompleteSaleAndPdf,
                    enabled = !cartState.isSubmitting && !isGeneratingPdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("generate_pdf_invoice_button"),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PDF Only",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveProfitStatusBar(
    cartState: BillingCartState,
    currency: String,
) {
    val netProfit = cartState.netProfit
    val isProfit = netProfit > 0.009
    val isBreakEven = abs(netProfit) <= 0.009
    val hasReturn = cartState.returnedItems.isNotEmpty()

    val statusColor = when {
        isProfit -> MaterialTheme.colorScheme.primary
        isBreakEven -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.error
    }
    val onStatusColor = when {
        isProfit -> MaterialTheme.colorScheme.onPrimary
        isBreakEven -> MaterialTheme.colorScheme.onSecondary
        else -> MaterialTheme.colorScheme.onError
    }
    val bgColor = when {
        isProfit -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        isBreakEven -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
    }
    val statusIcon = when {
        isProfit -> Icons.AutoMirrored.Rounded.TrendingUp
        isBreakEven -> Icons.Rounded.DragHandle
        else -> Icons.AutoMirrored.Rounded.TrendingDown
    }
    val statusLabel = when {
        isProfit -> "Net Profit"
        isBreakEven -> "Break-even"
        else -> "Net Loss"
    }

    fun formatSignedWhole(amount: Double): String {
        val rounded = abs(amount).roundToLong()
        return if (amount < -0.5) "-$currency$rounded" else "$currency$rounded"
    }

    Surface(
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_profit_status_bar"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasReturn) "Net Cost" else "Cost Price",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Text(
                            text = formatSignedWhole(cartState.netCostPrice),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasReturn) "Net Sell (Exch.)" else "Sell (After Disc.)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Text(
                            text = formatSignedWhole(cartState.netSellAfterDiscount),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = statusColor,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = statusLabel,
                                tint = onStatusColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onStatusColor.copy(alpha = 0.85f),
                                    maxLines = 1,
                                )
                                val profitSign = if (netProfit >= -0.009) "+" else "-"
                                Text(
                                    text = "$profitSign$currency${abs(netProfit).roundToLong()}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = onStatusColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                if (hasReturn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Return Cost Adjusted: -$currency${cartState.returnCostPrice.roundToLong()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Text(
                            text = "Return Sell Adjusted: -$currency${cartState.returnSellPrice.roundToLong()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                        )
                    }
                }
            }
            HorizontalDivider(
                thickness = 1.5.dp,
                color = statusColor.copy(alpha = 0.4f),
            )
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
            ),
            color = valueColor,
        )
    }
}

@Composable
private fun HeldBillsSheet(
    heldBills: List<HeldBill>,
    currency: String,
    onResume: (HeldBill) -> Unit,
    onDelete: (HeldBill) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PauseCircleOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Held Bills",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = if (heldBills.isEmpty()) {
                        "Park active bills at the counter to serve the next customer."
                    } else {
                        "${heldBills.size} parked ${if (heldBills.size == 1) "bill" else "bills"} waiting"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (heldBills.isEmpty()) {
            EmptyStateView(
                title = "No held bills",
                subtitle = "Tap Hold inside the cart to save a customer's bill and resume it later.",
            )
            Spacer(modifier = Modifier.height(16.dp))
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(heldBills, key = { it.id }) { bill ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("held_bill_card_${bill.id}"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bill.label.ifBlank { "Held Bill" },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${bill.itemCount} ${if (bill.itemCount == 1L) "item" else "items"} • ${bill.formattedTime}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = formatMoney(bill.estimatedTotal, currency),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onResume(bill) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("resume_held_bill_button_${bill.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Resume Bill")
                                }
                                IconButton(
                                    onClick = { onDelete(bill) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("discard_held_bill_button_${bill.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Discard held bill",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

