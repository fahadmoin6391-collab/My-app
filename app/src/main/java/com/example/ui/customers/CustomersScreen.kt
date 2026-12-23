package com.example.ui.customers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Loyalty
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.data.model.LoyaltyTransaction
import com.example.data.model.UiState
import com.example.data.model.formatMoney
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.SearchFilterField
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.utils.WhatsAppHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    customersState: UiState<List<Customer>>,
    invoicesState: UiState<List<Invoice>>,
    profile: BusinessProfile?,
    onSaveCustomer: (
        existingId: String?,
        name: String,
        phone: String,
        email: String,
        address: String,
        taxId: String,
        dueBalance: Double,
        onDone: () -> Unit,
    ) -> Unit,
    onSettleDue: (Customer, Double, () -> Unit) -> Unit,
    onDeleteCustomer: (Customer) -> Unit,
    onShareInvoicePdf: (Invoice) -> Unit,
    loyaltyTransactionsState: UiState<List<LoyaltyTransaction>> = UiState.Success(emptyList()),
) {
    val context = LocalContext.current
    val currency = profile?.currencySymbol ?: "$"
    var searchQuery by remember { mutableStateOf("") }
    var filterDuesOnly by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var detailCustomer by remember { mutableStateOf<Customer?>(null) }
    var settleCustomer by remember { mutableStateOf<Customer?>(null) }
    var customerToDelete by remember { mutableStateOf<Customer?>(null) }

    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val allInvoices = (invoicesState as? UiState.Success)?.data.orEmpty()
    val allLoyaltyTx = (loyaltyTransactionsState as? UiState.Success)?.data.orEmpty()
    val totalSales = remember(customers) { customers.sumOf { it.totalSpent } }
    val totalDues = remember(customers) { customers.sumOf { it.dueBalance } }

    val filtered = remember(customers, searchQuery, filterDuesOnly) {
        customers.filter { c ->
            val matchDue = !filterDuesOnly || c.dueBalance > 0.009
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                c.name.lowercase().contains(q) ||
                c.phone.lowercase().contains(q) ||
                c.email.lowercase().contains(q)
            matchDue && matchQuery
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_customer_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add customer")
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
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricKpiCard(
                    label = "Customers",
                    value = customers.size.toString(),
                    icon = Icons.Rounded.Group,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(0.9f),
                )
                MetricKpiCard(
                    label = "Total Sales",
                    value = formatMoney(totalSales, currency),
                    icon = Icons.Rounded.Payments,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1.2f),
                )
                MetricKpiCard(
                    label = "Dues",
                    value = formatMoney(totalDues, currency),
                    icon = Icons.Rounded.AccountBalanceWallet,
                    containerColor = if (totalDues > 0.0) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (totalDues > 0.0) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1.2f),
                )
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchFilterField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search name, phone, or email",
                    testTag = "customers_search_input",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !filterDuesOnly,
                        onClick = { filterDuesOnly = false },
                        label = { Text("All (${customers.size})") },
                    )
                    FilterChip(
                        selected = filterDuesOnly,
                        onClick = { filterDuesOnly = true },
                        label = { Text("Has Dues (${customers.count { it.dueBalance > 0.009 }})") },
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            when (customersState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    EmptyStateView(
                        title = "Unable to load customers",
                        subtitle = customersState.message,
                    )
                }
                is UiState.Success -> {
                    if (customers.isEmpty()) {
                        EmptyStateView(
                            title = "No customers saved",
                            subtitle = "Keep contact info, GST/Tax IDs, purchase history, and credit balances in one ledger.",
                            actionLabel = "Add Customer",
                            onAction = {
                                editingCustomer = null
                                showEditor = true
                            },
                            actionTestTag = "customers_empty_add_button",
                        )
                    } else if (filtered.isEmpty()) {
                        EmptyStateView(
                            title = "No matching customers",
                            subtitle = "Try another name or clear your filter.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(filtered, key = { it.id }) { customer ->
                                CustomerLedgerCard(
                                    customer = customer,
                                    currency = currency,
                                    onClick = { detailCustomer = customer },
                                    onSettle = { settleCustomer = customer },
                                    onSendReminder = {
                                        WhatsAppHelper.sendUdhaarReminder(context, customer, profile)
                                    },
                                    onEdit = {
                                        editingCustomer = customer
                                        showEditor = true
                                    },
                                    onDelete = { customerToDelete = customer },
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
            CustomerEditorSheet(
                existing = editingCustomer,
                currency = currency,
                onSave = { name, phone, email, address, taxId, due ->
                    onSaveCustomer(editingCustomer?.id, name, phone, email, address, taxId, due) {
                        showEditor = false
                    }
                },
            )
        }
    }

    detailCustomer?.let { customer ->
        val customerInvoices = remember(allInvoices, customer.id) {
            allInvoices.filter { it.customerId == customer.id }
        }
        val customerLoyalty = remember(allLoyaltyTx, customer.id) {
            allLoyaltyTx.filter { it.customerId == customer.id }
        }
        ModalBottomSheet(
            onDismissRequest = { detailCustomer = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            CustomerDetailSheet(
                customer = customer,
                invoices = customerInvoices,
                loyaltyTransactions = customerLoyalty,
                currency = currency,
                onSettle = {
                    detailCustomer = null
                    settleCustomer = customer
                },
                onSendReminder = {
                    WhatsAppHelper.sendUdhaarReminder(context, customer, profile)
                },
                onShareInvoicePdf = onShareInvoicePdf,
            )
        }
    }

    settleCustomer?.let { customer ->
        SettleDueDialog(
            customer = customer,
            currency = currency,
            onConfirm = { amount ->
                onSettleDue(customer, amount) { settleCustomer = null }
            },
            onDismiss = { settleCustomer = null },
        )
    }

    customerToDelete?.let { customer ->
        ConfirmDeleteDialog(
            title = "Delete customer?",
            message = "Delete \"${customer.name}\" from your customer ledger? Past invoices remain saved.",
            onConfirm = {
                onDeleteCustomer(customer)
                customerToDelete = null
            },
            onDismiss = { customerToDelete = null },
        )
    }
}

@Composable
private fun CustomerLedgerCard(
    customer: Customer,
    currency: String,
    onClick: () -> Unit,
    onSettle: () -> Unit,
    onSendReminder: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val initials = customer.name.trim()
        .split(Regex("\\s+"))
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "C" }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = customer.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (customer.loyaltyPoints > 0L) {
                            StatusPill(
                                text = "${customer.loyaltyPoints} pts",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                    if (customer.phone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = customer.phone,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${customer.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${customer.name}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column {
                        Text("Spent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = formatMoney(customer.totalSpent, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                        )
                    }
                    Column {
                        Text("Bills", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = customer.invoiceCount.toString(),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                        )
                    }
                    Column {
                        Text("Due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = formatMoney(customer.dueBalance, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                            color = if (customer.dueBalance > 0.009) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                    }
                }

                if (customer.dueBalance > 0.009) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onSendReminder,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("whatsapp_remind_${customer.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = "Send WhatsApp reminder to ${customer.name}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        OutlinedButton(
                            onClick = onSettle,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Settle")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerEditorSheet(
    existing: Customer?,
    currency: String,
    onSave: (name: String, phone: String, email: String, address: String, taxId: String, due: Double) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var email by remember { mutableStateOf(existing?.email.orEmpty()) }
    var address by remember { mutableStateOf(existing?.address.orEmpty()) }
    var taxId by remember { mutableStateOf(existing?.taxId.orEmpty()) }
    var dueText by remember { mutableStateOf(existing?.dueBalance?.toString() ?: "0") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (existing == null) "Add Customer" else "Edit Customer",
            style = MaterialTheme.typography.headlineSmall,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; errorMsg = null },
            label = { Text("Full Name *") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("customer_name_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = dueText,
                onValueChange = { dueText = it },
                label = { Text("Due ($currency)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.9f),
            )
        }
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Billing Address") },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = taxId,
            onValueChange = { taxId = it },
            label = { Text("Tax / GST ID (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        if (errorMsg != null) {
            Text(
                text = errorMsg.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Button(
            onClick = {
                val cleanName = name.trim()
                val due = dueText.toDoubleOrNull() ?: 0.0
                when {
                    cleanName.isBlank() -> errorMsg = "Enter the customer's name."
                    due < 0.0 -> errorMsg = "Due balance cannot be negative."
                    else -> onSave(cleanName, phone, email, address, taxId, due)
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_customer_button"),
        ) {
            Text(if (existing == null) "Save Customer" else "Update Customer")
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun CustomerDetailSheet(
    customer: Customer,
    invoices: List<Invoice>,
    loyaltyTransactions: List<LoyaltyTransaction>,
    currency: String,
    onSettle: () -> Unit,
    onSendReminder: () -> Unit,
    onShareInvoicePdf: (Invoice) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = customer.name, style = MaterialTheme.typography.headlineSmall)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (customer.phone.isNotBlank()) Text("Phone: ${customer.phone}", style = MaterialTheme.typography.bodyMedium)
            if (customer.email.isNotBlank()) Text("Email: ${customer.email}", style = MaterialTheme.typography.bodyMedium)
            if (customer.address.isNotBlank()) Text("Address: ${customer.address}", style = MaterialTheme.typography.bodyMedium)
            if (customer.taxId.isNotBlank()) Text("Tax ID: ${customer.taxId}", style = MaterialTheme.typography.bodyMedium)
        }

        // Loyalty Points Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Loyalty,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                    Column {
                        Text(
                            text = "Loyalty Points",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Lifetime earned: ${customer.lifetimePointsEarned} pts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = "${customer.loyaltyPoints} pts",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }

        if (customer.dueBalance > 0.009) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onSettle,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("Settle (${formatMoney(customer.dueBalance, currency)})", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onSendReminder,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("detail_whatsapp_remind_button"),
                ) {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Remind")
                }
            }
        }

        if (loyaltyTransactions.isNotEmpty()) {
            Text(
                text = "Recent Points Activity",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
            loyaltyTransactions.take(6).forEach { tx ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.note.ifBlank { tx.type }, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                            Text(tx.formattedDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = if (tx.pointsDelta >= 0) "+${tx.pointsDelta} pts" else "${tx.pointsDelta} pts",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                            color = if (tx.pointsDelta >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        Text(
            text = "Purchase History (${invoices.size})",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (invoices.isEmpty()) {
            Text(
                text = "No invoices billed to this customer yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            invoices.forEach { inv ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = inv.invoiceNumber,
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "${inv.formattedShortDate} • ${formatMoney(inv.grandTotal, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StatusPill(
                                text = inv.parsedStatus.label,
                                containerColor = when (inv.parsedStatus) {
                                    InvoiceStatus.PAID -> MaterialTheme.colorScheme.primaryContainer
                                    InvoiceStatus.PARTIAL -> MaterialTheme.colorScheme.secondaryContainer
                                    InvoiceStatus.DUE -> MaterialTheme.colorScheme.errorContainer
                                },
                                contentColor = when (inv.parsedStatus) {
                                    InvoiceStatus.PAID -> MaterialTheme.colorScheme.onPrimaryContainer
                                    InvoiceStatus.PARTIAL -> MaterialTheme.colorScheme.onSecondaryContainer
                                    InvoiceStatus.DUE -> MaterialTheme.colorScheme.onErrorContainer
                                },
                            )
                            IconButton(
                                onClick = { onShareInvoicePdf(inv) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share ${inv.invoiceNumber} PDF",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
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
private fun SettleDueDialog(
    customer: Customer,
    currency: String,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var amountText by remember { mutableStateOf(String.format("%.2f", customer.dueBalance)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settle Due Balance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${customer.name} owes ${formatMoney(customer.dueBalance, currency)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("Payment Amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        errorMsg = "Enter a valid amount greater than zero."
                    } else {
                        onConfirm(amount)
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
