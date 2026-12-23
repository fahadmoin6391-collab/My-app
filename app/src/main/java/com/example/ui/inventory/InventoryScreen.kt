package com.example.ui.inventory

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.data.model.BusinessProfile
import com.example.data.model.DefaultProductCategories
import com.example.data.model.DefaultUnits
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.data.model.formatMoney
import com.example.data.model.generateStoreBarcode
import com.example.pdf.LabelPrintItem
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.QuantityStepper
import com.example.ui.components.SearchFilterField
import com.example.ui.components.StatusPill
import com.example.ui.components.copyProductImageToInternalStorage
import com.example.ui.scanner.BarcodeScannerDialog
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    productsState: UiState<List<Product>>,
    profile: BusinessProfile?,
    onSaveProduct: (
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        costPrice: Double,
        sellPrice: Double,
        stockQty: Long,
        lowStockThreshold: Long,
        taxRate: Double,
        barcode: String,
        size: String,
        color: String,
        imagePath: String,
        notes: String,
        onDone: () -> Unit,
    ) -> Unit,
    onAdjustStock: (Product, Long) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    isPrintingLabels: Boolean = false,
    onPrintLabels: (List<LabelPrintItem>, () -> Unit) -> Unit = { _, done -> done() },
) {
    val currency = profile?.currencySymbol ?: "$"
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("All") }
    var showEditor by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var productToDelete by remember { mutableStateOf<Product?>(null) }
    var showLabelPrintSheet by remember { mutableStateOf(false) }

    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val totalValue = remember(products) { products.sumOf { it.stockValue } }
    val lowStockCount = remember(products) { products.count { it.lowStockAlert } }
    val categories = remember(products) {
        listOf("All", "Low Stock") + products.map { it.category }.distinct().sorted()
    }
    val filtered = remember(products, searchQuery, filterMode) {
        products.filter { p ->
            val matchFilter = when (filterMode) {
                "All" -> true
                "Low Stock" -> p.lowStockAlert
                else -> p.category == filterMode
            }
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.barcode.lowercase().contains(q) ||
                p.size.lowercase().contains(q) ||
                p.color.lowercase().contains(q)
            matchFilter && matchQuery
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_product_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add product")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // KPI Summary Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricKpiCard(
                    label = "SKUs",
                    value = products.size.toString(),
                    icon = Icons.Rounded.Inventory2,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                MetricKpiCard(
                    label = "Stock Value",
                    value = formatMoney(totalValue, currency),
                    icon = Icons.Rounded.Payments,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1.3f),
                )
                MetricKpiCard(
                    label = "Low Stock",
                    value = lowStockCount.toString(),
                    icon = Icons.Rounded.WarningAmber,
                    containerColor = if (lowStockCount > 0) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (lowStockCount > 0) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            // Search + Chips
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchFilterField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search name, SKU, size, color",
                    testTag = "inventory_search_input",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { showLabelPrintSheet = true },
                        enabled = products.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_label_print_button"),
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print Labels", maxLines = 1)
                    }
                    categories.forEach { cat ->
                        FilterChip(
                            selected = filterMode == cat,
                            onClick = { filterMode = cat },
                            label = { Text(cat, maxLines = 1) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            when (productsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    EmptyStateView(
                        title = "Inventory unavailable",
                        subtitle = productsState.message,
                    )
                }
                is UiState.Success -> {
                    if (products.isEmpty()) {
                        EmptyStateView(
                            title = "Your shelf is empty",
                            subtitle = "Add your first product with SKU, pricing, tax rate, and stock count.",
                            actionLabel = "Add Product",
                            onAction = {
                                editingProduct = null
                                showEditor = true
                            },
                            actionTestTag = "inventory_empty_add_button",
                        )
                    } else if (filtered.isEmpty()) {
                        EmptyStateView(
                            title = "No products match",
                            subtitle = "Try clearing your search or switching filters.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(filtered, key = { it.id }) { product ->
                                InventoryProductCard(
                                    product = product,
                                    currency = currency,
                                    onAdjustStock = { delta -> onAdjustStock(product, delta) },
                                    onEdit = {
                                        editingProduct = product
                                        showEditor = true
                                    },
                                    onDelete = { productToDelete = product },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ModalBottomSheet(
            onDismissRequest = { showEditor = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            ProductEditorSheet(
                existing = editingProduct,
                defaultTaxRate = profile?.defaultTaxRate ?: 0.0,
                currency = currency,
                onSave = { name, sku, category, unit, cost, sell, qty, threshold, tax, barcode, size, color, imagePath, notes ->
                    onSaveProduct(
                        editingProduct?.id,
                        name,
                        sku,
                        category,
                        unit,
                        cost,
                        sell,
                        qty,
                        threshold,
                        tax,
                        barcode,
                        size,
                        color,
                        imagePath,
                        notes,
                    ) { showEditor = false }
                },
            )
        }
    }

    if (showLabelPrintSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLabelPrintSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            LabelPrintSheet(
                products = products,
                currency = currency,
                isPrinting = isPrintingLabels,
                onPrint = { items ->
                    onPrintLabels(items) { showLabelPrintSheet = false }
                },
            )
        }
    }

    productToDelete?.let { product ->
        ConfirmDeleteDialog(
            title = "Delete product?",
            message = "Remove \"${product.name}\" from your inventory? Existing invoices will remain intact.",
            onConfirm = {
                onDeleteProduct(product)
                productToDelete = null
            },
            onDismiss = { productToDelete = null },
        )
    }
}

@Composable
private fun InventoryProductCard(
    product: Product,
    currency: String,
    onAdjustStock: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.Top,
                ) {
                    ProductThumbnail(
                        imagePath = product.imagePath,
                        contentDescription = "${product.name} thumbnail",
                        size = 52.dp,
                        cornerRadius = 8.dp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (product.outOfStock || product.lowStockAlert) {
                            StatusPill(
                                text = if (product.outOfStock) "Out of Stock" else "Low Stock",
                                containerColor = if (product.outOfStock) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (product.outOfStock) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                            )
                        }
                    }
                    Text(
                        text = "${product.category} • Cost: $currency${kotlin.math.round(product.costPrice).toLong()} | Sell: $currency${kotlin.math.round(product.sellPrice).toLong()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (product.size.isNotBlank() || product.color.isNotBlank()) {
                        val parts = buildList {
                            if (product.size.isNotBlank()) add("Size: ${product.size}")
                            if (product.color.isNotBlank()) add("Color: ${product.color}")
                        }
                        Text(
                            text = parts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (product.sku.isNotBlank()) {
                        Text(
                            text = "SKU ${product.sku}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        )
                    }
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${product.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${product.name}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column {
                        Text("Sell", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = formatMoney(product.sellPrice, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Column {
                        Text("Cost", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = formatMoney(product.costPrice, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Column {
                        Text("Tax", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${if (product.taxRate % 1.0 == 0.0) product.taxRate.toInt() else product.taxRate}%",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                QuantityStepper(
                    qty = product.stockQty,
                    onDecrement = { onAdjustStock(-1L) },
                    onIncrement = { onAdjustStock(1L) },
                    decrementContentDescription = "Decrease stock for ${product.name}",
                    incrementContentDescription = "Increase stock for ${product.name}",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorSheet(
    existing: Product?,
    defaultTaxRate: Double,
    currency: String,
    onSave: (
        name: String,
        sku: String,
        category: String,
        unit: String,
        cost: Double,
        sell: Double,
        qty: Long,
        threshold: Long,
        tax: Double,
        barcode: String,
        size: String,
        color: String,
        imagePath: String,
        notes: String,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var sku by remember { mutableStateOf(existing?.sku.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category ?: DefaultProductCategories.first()) }
    var unit by remember { mutableStateOf(existing?.unit ?: DefaultUnits.first()) }
    var costText by remember { mutableStateOf(existing?.costPrice?.toString().orEmpty()) }
    var sellText by remember { mutableStateOf(existing?.sellPrice?.toString().orEmpty()) }
    var stockText by remember { mutableStateOf(existing?.stockQty?.toString() ?: "10") }
    var thresholdText by remember { mutableStateOf(existing?.lowStockThreshold?.toString() ?: "5") }
    var taxText by remember {
        mutableStateOf(
            if (existing != null) existing.taxRate.toString() else if (defaultTaxRate > 0.0) defaultTaxRate.toString() else "0"
        )
    }
    var barcode by remember { mutableStateOf(existing?.barcode.orEmpty()) }
    var size by remember { mutableStateOf(existing?.size.orEmpty()) }
    var color by remember { mutableStateOf(existing?.color.orEmpty()) }
    var imagePath by remember { mutableStateOf(existing?.imagePath.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var sizeColorInvalid by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = copyProductImageToInternalStorage(context, uri)
                if (savedPath != null) {
                    imagePath = savedPath
                } else {
                    errorMsg = "Could not load selected photo."
                }
            }
        }
    }

    var catExpanded by remember { mutableStateOf(false) }
    var unitExpanded by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (existing == null) "Add Product" else "Edit Product",
            style = MaterialTheme.typography.headlineSmall,
        )

        // Product Photo Picker (Zero-permission Android Photo Picker)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProductThumbnail(
                imagePath = imagePath,
                contentDescription = "Product photo preview",
                size = 52.dp,
                cornerRadius = 8.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("pick_product_photo_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (imagePath.isBlank()) "Add Photo" else "Change Photo")
                }
                if (imagePath.isNotBlank()) {
                    TextButton(
                        onClick = { imagePath = "" },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("remove_product_photo_button"),
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it; errorMsg = null },
            label = { Text("Product Name *") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("product_name_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = size,
                onValueChange = {
                    size = it
                    if (sizeColorInvalid && it.isNotBlank() && color.isNotBlank()) {
                        sizeColorInvalid = false
                        errorMsg = null
                    }
                },
                label = { Text("Size *") },
                isError = sizeColorInvalid && size.trim().isEmpty(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_size_input"),
            )
            OutlinedTextField(
                value = color,
                onValueChange = {
                    color = it
                    if (sizeColorInvalid && size.isNotBlank() && it.isNotBlank()) {
                        sizeColorInvalid = false
                        errorMsg = null
                    }
                },
                label = { Text("Color *") },
                isError = sizeColorInvalid && color.trim().isEmpty(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_color_input"),
            )
        }

        OutlinedTextField(
            value = sku,
            onValueChange = { sku = it },
            label = { Text("SKU (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = barcode,
                onValueChange = { barcode = it },
                label = { Text("Barcode") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_barcode_input"),
            )
            IconButton(
                onClick = { showBarcodeScanner = true },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("product_scan_barcode_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = "Scan barcode",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(
                onClick = { barcode = generateStoreBarcode() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("product_generate_barcode_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoFixHigh,
                    contentDescription = "Generate barcode",
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        if (showBarcodeScanner) {
            BarcodeScannerDialog(
                title = "Scan Product Barcode",
                subtitle = "Scan the item's tag to fill the barcode field",
                continuous = false,
                onBarcodeScanned = { scanned ->
                    barcode = scanned
                    showBarcodeScanner = false
                },
                onDismiss = { showBarcodeScanner = false },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ExposedDropdownMenuBox(
                expanded = catExpanded,
                onExpandedChange = { catExpanded = it },
                modifier = Modifier.weight(1.3f),
            ) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catExpanded) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
                )
                ExposedDropdownMenu(
                    expanded = catExpanded,
                    onDismissRequest = { catExpanded = false },
                ) {
                    DefaultProductCategories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                category = cat
                                catExpanded = false
                            },
                        )
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = unitExpanded,
                onExpandedChange = { unitExpanded = it },
                modifier = Modifier.weight(0.9f),
            ) {
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unit") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(unitExpanded) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
                )
                ExposedDropdownMenu(
                    expanded = unitExpanded,
                    onDismissRequest = { unitExpanded = false },
                ) {
                    DefaultUnits.forEach { u ->
                        DropdownMenuItem(
                            text = { Text(u) },
                            onClick = {
                                unit = u
                                unitExpanded = false
                            },
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = costText,
                onValueChange = { costText = it },
                label = { Text("Cost ($currency)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = sellText,
                onValueChange = { sellText = it; errorMsg = null },
                label = { Text("Sell Price ($currency) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_sell_price_input"),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = stockText,
                onValueChange = { stockText = it },
                label = { Text("Stock Qty") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_stock_input"),
            )
            OutlinedTextField(
                value = thresholdText,
                onValueChange = { thresholdText = it },
                label = { Text("Low Alert") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = taxText,
                onValueChange = { taxText = it },
                label = { Text("Tax %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.9f),
            )
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        if (errorMsg != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_form_error_banner"),
            ) {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
        }

        Button(
            onClick = {
                val cleanName = name.trim()
                val cleanSize = size.trim()
                val cleanColor = color.trim()
                val sell = sellText.toDoubleOrNull()
                val cost = costText.toDoubleOrNull() ?: 0.0
                val qty = stockText.toLongOrNull() ?: 0L
                val threshold = thresholdText.toLongOrNull() ?: 5L
                val tax = taxText.toDoubleOrNull() ?: 0.0
                if (cleanSize.isEmpty() || cleanColor.isEmpty()) {
                    sizeColorInvalid = true
                    errorMsg = "Size aur Color bharna zaroori hai!"
                    return@Button
                }
                sizeColorInvalid = false
                when {
                    cleanName.isBlank() -> errorMsg = "Enter a product name."
                    sell == null || sell < 0.0 -> errorMsg = "Enter a valid selling price."
                    cost < 0.0 -> errorMsg = "Cost price cannot be negative."
                    qty < 0L -> errorMsg = "Stock quantity cannot be negative."
                    tax < 0.0 || tax > 100.0 -> errorMsg = "Tax rate must be 0–100%."
                    else -> onSave(cleanName, sku, category, unit, cost, sell, qty, threshold, tax, barcode, cleanSize, cleanColor, imagePath, notes)
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_product_button"),
        ) {
            Text(if (existing == null) "Save Product" else "Update Product")
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
