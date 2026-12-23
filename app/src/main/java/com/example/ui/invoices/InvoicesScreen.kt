package com.example.ui.invoices

import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessProfile
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.UiState
import com.example.data.model.formatMoney
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.SearchFilterField
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono

@Composable
fun InvoicesScreen(
    invoicesState: UiState<List<Invoice>>,
    profile: BusinessProfile?,
    isGeneratingPdf: Boolean,
    onSharePdf: (Invoice) -> Unit,
    onShareCashMemo: (Invoice) -> Unit,
    onOpenPdf: (Invoice) -> Unit,
    onExportPdf: (Invoice, android.net.Uri) -> Unit,
    onRecordPayment: (Invoice, Double, PaymentMethod, () -> Unit) -> Unit,
    onDeleteInvoice: (Invoice) -> Unit,
    onNavigateToBilling: () -> Unit,
) {
    val currency = profile?.currencySymbol ?: "$"
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("All") }
    var paymentTarget by remember { mutableStateOf<Invoice?>(null) }
    var deleteTarget by remember { mutableStateOf<Invoice?>(null) }
    var pendingSaveInvoice by remember { mutableStateOf<Invoice?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        val inv = pendingSaveInvoice
        if (uri != null && inv != null) {
            onExportPdf(inv, uri)
        }
        pendingSaveInvoice = null
    }

    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()
    val totalRevenue = remember(invoices) { invoices.sumOf { it.grandTotal } }
    val totalCollected = remember(invoices) { invoices.sumOf { it.amountPaid } }
    val totalPending = remember(invoices) { invoices.sumOf { it.balanceDue } }

    val filtered = remember(invoices, searchQuery, statusFilter) {
        invoices.filter { inv ->
            val matchStatus = statusFilter == "All" || inv.parsedStatus.label == statusFilter
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                inv.invoiceNumber.lowercase().contains(q) ||
                inv.customerName.lowercase().contains(q)
            matchStatus && matchQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetricKpiCard(
                label = "Revenue",
                value = formatMoney(totalRevenue, currency),
                icon = Icons.Rounded.ReceiptLong,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            MetricKpiCard(
                label = "Collected",
                value = formatMoney(totalCollected, currency),
                icon = Icons.Rounded.CheckCircle,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f),
            )
            MetricKpiCard(
                label = "Pending",
                value = formatMoney(totalPending, currency),
                icon = Icons.Rounded.AccountBalanceWallet,
                containerColor = if (totalPending > 0.009) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                contentColor = if (totalPending > 0.009) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.weight(1f),
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchFilterField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search invoice # or customer",
                testTag = "invoices_search_input",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("All", "Paid", "Partial", "Due").forEach { status ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = { statusFilter = status },
                        label = { Text(status) },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when (invoicesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                EmptyStateView(
                    title = "Unable to load invoices",
                    subtitle = invoicesState.message,
                )
            }
            is UiState.Success -> {
                if (invoices.isEmpty()) {
                    EmptyStateView(
                        title = "No invoices created yet",
                        subtitle = "Complete a sale on the Billing screen to automatically generate and share a branded PDF invoice.",
                        actionLabel = "Open Billing",
                        onAction = onNavigateToBilling,
                        actionTestTag = "invoices_go_billing_button",
                    )
                } else if (filtered.isEmpty()) {
                    EmptyStateView(
                        title = "No matching invoices",
                        subtitle = "Adjust your search or status filter.",
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(filtered, key = { it.id }) { invoice ->
                            InvoiceHistoryCard(
                                invoice = invoice,
                                currency = currency,
                                isGeneratingPdf = isGeneratingPdf,
                                onSharePdf = { onSharePdf(invoice) },
                                onShareCashMemo = { onShareCashMemo(invoice) },
                                onOpenPdf = { onOpenPdf(invoice) },
                                onSavePdf = {
                                    pendingSaveInvoice = invoice
                                    savePdfLauncher.launch("${invoice.invoiceNumber}.pdf")
                                },
                                onRecordPayment = { paymentTarget = invoice },
                                onDelete = { deleteTarget = invoice },
                            )
                        }
                    }
                }
            }
        }
    }

    paymentTarget?.let { invoice ->
        RecordPaymentDialog(
            invoice = invoice,
            currency = currency,
            onConfirm = { amount, method ->
                onRecordPayment(invoice, amount, method) { paymentTarget = null }
            },
            onDismiss = { paymentTarget = null },
        )
    }

    deleteTarget?.let { invoice ->
        ConfirmDeleteDialog(
            title = "Delete invoice?",
            message = "Delete ${invoice.invoiceNumber}? Stock quantities will not be restored automatically.",
            onConfirm = {
                onDeleteInvoice(invoice)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun InvoiceHistoryCard(
    invoice: Invoice,
    currency: String,
    isGeneratingPdf: Boolean,
    onSharePdf: () -> Unit,
    onShareCashMemo: () -> Unit,
    onOpenPdf: () -> Unit,
    onSavePdf: () -> Unit,
    onRecordPayment: () -> Unit,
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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = invoice.invoiceNumber,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        StatusPill(
                            text = invoice.parsedStatus.label,
                            containerColor = when (invoice.parsedStatus) {
                                InvoiceStatus.PAID -> MaterialTheme.colorScheme.primaryContainer
                                InvoiceStatus.PARTIAL -> MaterialTheme.colorScheme.secondaryContainer
                                InvoiceStatus.DUE -> MaterialTheme.colorScheme.errorContainer
                            },
                            contentColor = when (invoice.parsedStatus) {
                                InvoiceStatus.PAID -> MaterialTheme.colorScheme.onPrimaryContainer
                                InvoiceStatus.PARTIAL -> MaterialTheme.colorScheme.onSecondaryContainer
                                InvoiceStatus.DUE -> MaterialTheme.colorScheme.onErrorContainer
                            },
                        )
                    }
                    Text(
                        text = invoice.customerName,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${invoice.formattedDate} • ${invoice.parsedPaymentMethod.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatMoney(invoice.grandTotal, currency),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (invoice.returnAmount > 0.009) {
                        Text(
                            text = "Ret -${formatMoney(invoice.returnAmount, currency)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    if (invoice.balanceDue > 0.009) {
                        Text(
                            text = "Due ${formatMoney(invoice.balanceDue, currency)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onSharePdf,
                    enabled = !isGeneratingPdf,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("invoice_share_pdf_${invoice.id}"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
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
                        .testTag("invoice_cash_memo_${invoice.id}"),
                ) {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cash Memo", maxLines = 1)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onOpenPdf,
                    enabled = !isGeneratingPdf,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("invoice_open_pdf_${invoice.id}"),
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preview", maxLines = 1)
                }
                TextButton(
                    onClick = onSavePdf,
                    enabled = !isGeneratingPdf,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("invoice_save_pdf_${invoice.id}"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save", maxLines = 1)
                }
                if (invoice.parsedStatus != InvoiceStatus.PAID) {
                    TextButton(
                        onClick = onRecordPayment,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("invoice_record_payment_${invoice.id}"),
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pay", maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("invoice_delete_${invoice.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ${invoice.invoiceNumber}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordPaymentDialog(
    invoice: Invoice,
    currency: String,
    onConfirm: (Double, PaymentMethod) -> Unit,
    onDismiss: () -> Unit,
) {
    var amountText by remember { mutableStateOf(String.format("%.2f", invoice.balanceDue)) }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${invoice.invoiceNumber} • Balance due: ${formatMoney(invoice.balanceDue, currency)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("Amount Received ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(PaymentMethod.CASH, PaymentMethod.CARD, PaymentMethod.UPI).forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.label) },
                        )
                    }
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
                        errorMsg = "Enter a valid positive amount."
                    } else {
                        onConfirm(amt, method)
                    }
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
