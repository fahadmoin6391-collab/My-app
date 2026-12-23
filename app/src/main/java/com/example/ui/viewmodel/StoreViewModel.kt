package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiInsightsUiState
import com.example.ai.BusinessInsightsService
import com.example.data.DbService
import com.example.data.local.ShopPreferences
import com.example.data.model.BusinessProfile
import com.example.data.model.CartItem
import com.example.data.model.Customer
import com.example.data.model.DiscountType
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.HeldBill
import com.example.data.model.InventoryLog
import com.example.data.model.Invoice
import com.example.data.model.LoyaltyTransaction
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderLineItem
import com.example.data.model.PurchaseOrderStatus
import com.example.data.model.SalaryPayment
import com.example.data.model.StaffMember
import com.example.data.model.Supplier
import com.example.data.model.SupplierPayment
import com.example.data.model.UiState
import com.example.data.model.calculateBillTotals
import com.example.data.model.roundMoney
import com.example.pdf.LabelPdfService
import com.example.pdf.LabelPrintItem
import com.example.pdf.PdfService
import com.example.security.AccessRole
import com.example.security.PinHasher
import com.example.security.SecurityPreferences
import com.example.security.SecuritySettings
import com.example.ui.reports.ReportSummary
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BillingCartState(
    val items: List<CartItem> = emptyList(),
    val returnedItems: List<CartItem> = emptyList(),
    val selectedCustomer: Customer? = null,
    val walkInName: String = "",
    val walkInPhone: String = "",
    val discountType: DiscountType = DiscountType.FLAT,
    val discountValueText: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val amountPaidText: String = "",
    val cashPaidText: String = "",
    val upiPaidText: String = "",
    val amountPaidManuallyEdited: Boolean = false,
    val notes: String = "",
    val redeemPointsEnabled: Boolean = false,
    val loyaltyConfig: SecuritySettings = SecuritySettings(),
    val isSubmitting: Boolean = false,
    val lastGeneratedInvoice: Invoice? = null,
    val lastGeneratedPdfFile: File? = null,
) {
    val discountValue: Double get() = discountValueText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val cartCostPrice: Double get() = items.sumOf { it.product.costPrice * it.qty }
    val returnCostPrice: Double get() = returnedItems.sumOf { it.product.costPrice * it.qty }
    val returnSellPrice: Double get() = returnedItems.sumOf { it.lineTotal }
    val returnTotal: Double get() = returnSellPrice
    private val baseTotals get() = calculateBillTotals(items, discountType, discountValue, returnedItems, 0.0)
    val maxRedeemablePoints: Long
        get() {
            val cust = selectedCustomer ?: return 0L
            if (!loyaltyConfig.loyaltyEnabled || cust.loyaltyPoints <= 0L) return 0L
            val preNet = baseTotals.netPayable
            if (preNet <= 0.0) return 0L
            val maxByPct = preNet * (loyaltyConfig.maxRedeemPercent / 100.0)
            val pointVal = loyaltyConfig.pointValue.coerceAtLeast(0.1)
            val maxPtsByBill = (maxByPct / pointVal).toLong().coerceAtLeast(0L)
            return minOf(cust.loyaltyPoints, maxPtsByBill)
        }
    val appliedRedeemedPoints: Long
        get() = if (redeemPointsEnabled) maxRedeemablePoints else 0L
    val computedLoyaltyDiscount: Double
        get() = if (appliedRedeemedPoints > 0L) {
            (appliedRedeemedPoints * loyaltyConfig.pointValue).roundMoney()
        } else {
            0.0
        }
    val totals get() = calculateBillTotals(items, discountType, discountValue, returnedItems, computedLoyaltyDiscount)
    val netCostPrice: Double get() = cartCostPrice - returnCostPrice
    val netSellAfterDiscount: Double get() = totals.subtotal - totals.discountAmount - totals.loyaltyDiscount - returnSellPrice
    val netProfit: Double get() = netSellAfterDiscount - netCostPrice
    val netPayable: Double get() = totals.netPayable
    val itemCount: Long get() = items.sumOf { it.qty }
    val returnCount: Long get() = returnedItems.sumOf { it.qty }
    val resolvedCashPaid: Double
        get() = when (paymentMethod) {
            PaymentMethod.SPLIT, PaymentMethod.CREDIT -> cashPaidText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            PaymentMethod.CASH -> if (amountPaidManuallyEdited) {
                amountPaidText.toDoubleOrNull()?.coerceIn(0.0, totals.grandTotal) ?: 0.0
            } else {
                totals.grandTotal
            }
            else -> 0.0
        }
    val resolvedUpiPaid: Double
        get() = when (paymentMethod) {
            PaymentMethod.SPLIT, PaymentMethod.CREDIT -> upiPaidText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            PaymentMethod.UPI -> if (amountPaidManuallyEdited) {
                amountPaidText.toDoubleOrNull()?.coerceIn(0.0, totals.grandTotal) ?: 0.0
            } else {
                totals.grandTotal
            }
            else -> 0.0
        }
    val resolvedAmountPaid: Double
        get() = when (paymentMethod) {
            PaymentMethod.SPLIT -> (resolvedCashPaid + resolvedUpiPaid).coerceIn(0.0, totals.grandTotal)
            PaymentMethod.CREDIT -> {
                val splitSum = resolvedCashPaid + resolvedUpiPaid
                if (splitSum > 0.0) splitSum.coerceIn(0.0, totals.grandTotal)
                else if (amountPaidManuallyEdited) amountPaidText.toDoubleOrNull()?.coerceIn(0.0, totals.grandTotal) ?: 0.0
                else 0.0
            }
            else -> if (amountPaidManuallyEdited) {
                amountPaidText.toDoubleOrNull()?.coerceIn(0.0, totals.grandTotal) ?: 0.0
            } else {
                totals.grandTotal
            }
        }
    val balanceDue: Double
        get() = (totals.grandTotal - resolvedAmountPaid).coerceAtLeast(0.0)
}

class StoreViewModel(
    private val dbService: DbService,
) : ViewModel() {

    val productsState: StateFlow<UiState<List<Product>>> = dbService.observeProducts()
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing products", error)
            emit(UiState.Error(error.message ?: "Failed to load inventory"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val inventoryLogsState: StateFlow<UiState<List<InventoryLog>>> = dbService.observeInventoryLogs()
        .map<List<InventoryLog>, UiState<List<InventoryLog>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing inventory logs", error)
            emit(UiState.Error(error.message ?: "Failed to load stock history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val customersState: StateFlow<UiState<List<Customer>>> = dbService.observeCustomers()
        .map<List<Customer>, UiState<List<Customer>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing customers", error)
            emit(UiState.Error(error.message ?: "Failed to load customers"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val invoicesState: StateFlow<UiState<List<Invoice>>> = dbService.observeInvoices()
        .map<List<Invoice>, UiState<List<Invoice>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing invoices", error)
            emit(UiState.Error(error.message ?: "Failed to load invoices"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val businessProfile: StateFlow<BusinessProfile?> = dbService.observeBusinessProfile()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing business profile", error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val expensesState: StateFlow<UiState<List<Expense>>> = dbService.observeExpenses()
        .map<List<Expense>, UiState<List<Expense>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing expenses", error)
            emit(UiState.Error(error.message ?: "Failed to load expenses"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val staffState: StateFlow<UiState<List<StaffMember>>> = dbService.observeStaff()
        .map<List<StaffMember>, UiState<List<StaffMember>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing staff", error)
            emit(UiState.Error(error.message ?: "Failed to load staff"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val salaryPaymentsState: StateFlow<UiState<List<SalaryPayment>>> = dbService.observeSalaryPayments()
        .map<List<SalaryPayment>, UiState<List<SalaryPayment>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing salary payments", error)
            emit(UiState.Error(error.message ?: "Failed to load salary payments"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val aiService = BusinessInsightsService()

    val heldBillsState: StateFlow<UiState<List<HeldBill>>> = dbService.observeHeldBills()
        .map<List<HeldBill>, UiState<List<HeldBill>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing held bills", error)
            emit(UiState.Error(error.message ?: "Failed to load held bills"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val loyaltyTransactionsState: StateFlow<UiState<List<LoyaltyTransaction>>> = dbService.observeLoyaltyTransactions()
        .map<List<LoyaltyTransaction>, UiState<List<LoyaltyTransaction>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing loyalty transactions", error)
            emit(UiState.Error(error.message ?: "Failed to load loyalty history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val suppliersState: StateFlow<UiState<List<Supplier>>> = dbService.observeSuppliers()
        .map<List<Supplier>, UiState<List<Supplier>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing suppliers", error)
            emit(UiState.Error(error.message ?: "Failed to load suppliers"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val purchaseOrdersState: StateFlow<UiState<List<PurchaseOrder>>> = dbService.observePurchaseOrders()
        .map<List<PurchaseOrder>, UiState<List<PurchaseOrder>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing purchase orders", error)
            emit(UiState.Error(error.message ?: "Failed to load purchase orders"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val supplierPaymentsState: StateFlow<UiState<List<SupplierPayment>>> = dbService.observeSupplierPayments()
        .map<List<SupplierPayment>, UiState<List<SupplierPayment>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing supplier payments", error)
            emit(UiState.Error(error.message ?: "Failed to load supplier payments"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val _securitySettings = MutableStateFlow(SecuritySettings())
    val securitySettings: StateFlow<SecuritySettings> = _securitySettings.asStateFlow()

    private val _activeRole = MutableStateFlow(AccessRole.OWNER)
    val activeRole: StateFlow<AccessRole> = _activeRole.asStateFlow()

    private val _activeUserName = MutableStateFlow("Owner")
    val activeUserName: StateFlow<String> = _activeUserName.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _securityInitialized = MutableStateFlow(false)

    private val _aiInsightsState = MutableStateFlow<AiInsightsUiState>(AiInsightsUiState.Idle)
    val aiInsightsState: StateFlow<AiInsightsUiState> = _aiInsightsState.asStateFlow()

    private val _isPrintingLabels = MutableStateFlow(false)
    val isPrintingLabels: StateFlow<Boolean> = _isPrintingLabels.asStateFlow()

    private val _cartState = MutableStateFlow(BillingCartState())
    val cartState: StateFlow<BillingCartState> = _cartState.asStateFlow()

    private val _isGeneratingPdf = MutableStateFlow(false)
    val isGeneratingPdf: StateFlow<Boolean> = _isGeneratingPdf.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun initSecurity(context: Context) {
        if (_securityInitialized.value) return
        _securityInitialized.value = true
        val loaded = SecurityPreferences.load(context)
        _securitySettings.value = loaded
        _cartState.update { it.copy(loyaltyConfig = loaded) }
        if (loaded.lockEnabled && loaded.hasOwnerPin) {
            _isLocked.value = true
        }
    }

    fun setOwnerPin(context: Context, pin: String, enableLock: Boolean = true) {
        try {
            val updated = SecurityPreferences.setOwnerPin(context, pin, enableLock)
            _securitySettings.value = updated
            _cartState.update { it.copy(loyaltyConfig = updated) }
            showMessage("Owner PIN saved.")
        } catch (e: Exception) {
            showMessage(e.message ?: "PIN must be 4 to 6 digits.")
        }
    }

    fun setLockEnabled(context: Context, enabled: Boolean) {
        val updated = SecurityPreferences.setLockEnabled(context, enabled)
        _securitySettings.value = updated
        if (!enabled) _isLocked.value = false
    }

    fun clearOwnerPin(context: Context) {
        val updated = SecurityPreferences.clearOwnerPin(context)
        _securitySettings.value = updated
        _isLocked.value = false
        _activeRole.value = AccessRole.OWNER
        _activeUserName.value = "Owner"
        showMessage("App lock PIN removed.")
    }

    fun saveLoyaltyConfig(
        context: Context,
        enabled: Boolean,
        spendPerPoint: Double,
        pointValue: Double,
        maxRedeemPercent: Double,
    ) {
        val updated = SecurityPreferences.saveLoyaltyConfig(
            context = context,
            enabled = enabled,
            spendPerPoint = spendPerPoint,
            pointValue = pointValue,
            maxRedeemPercent = maxRedeemPercent,
        )
        _securitySettings.value = updated
        _cartState.update { it.copy(loyaltyConfig = updated) }
        showMessage("Loyalty settings saved.")
    }

    fun unlockSession(role: AccessRole, userName: String) {
        _activeRole.value = role
        _activeUserName.value = userName
        _isLocked.value = false
    }

    fun lockSession() {
        if (_securitySettings.value.hasOwnerPin) {
            _isLocked.value = true
        } else {
            showMessage("Set an Owner PIN in Settings first.")
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    // --- Cart Operations ---

    fun addToCart(product: Product) {
        if (product.stockQty <= 0L) {
            showMessage("${product.name} is out of stock. Update stock in Inventory first.")
            return
        }
        _cartState.update { state ->
            val existing = state.items.firstOrNull { it.product.id == product.id }
            val updatedItems = if (existing != null) {
                if (existing.qty >= product.stockQty) {
                    showMessage("Max available stock (${product.stockQty} ${product.unit}) reached.")
                    return@update state
                }
                state.items.map {
                    if (it.product.id == product.id) it.copy(product = product, qty = it.qty + 1L) else it
                }
            } else {
                state.items + CartItem(product = product, qty = 1L)
            }
            state.copy(items = updatedItems)
        }
    }

    fun updateCartQty(productId: String, newQty: Long) {
        _cartState.update { state ->
            val target = state.items.firstOrNull { it.product.id == productId } ?: return@update state
            if (newQty <= 0L) {
                state.copy(items = state.items.filterNot { it.product.id == productId })
            } else {
                val capped = newQty.coerceAtMost(target.product.stockQty)
                if (newQty > target.product.stockQty) {
                    showMessage("Only ${target.product.stockQty} ${target.product.unit} in stock.")
                }
                state.copy(
                    items = state.items.map {
                        if (it.product.id == productId) it.copy(qty = capped) else it
                    }
                )
            }
        }
    }

    fun removeFromCart(productId: String) {
        _cartState.update { state ->
            state.copy(items = state.items.filterNot { it.product.id == productId })
        }
    }

    // --- Returned / Exchange Items ---

    fun addReturnItem(product: Product) {
        _cartState.update { state ->
            val existing = state.returnedItems.firstOrNull { it.product.id == product.id }
            val updated = if (existing != null) {
                state.returnedItems.map {
                    if (it.product.id == product.id) it.copy(product = product, qty = it.qty + 1L) else it
                }
            } else {
                state.returnedItems + CartItem(product = product, qty = 1L)
            }
            state.copy(returnedItems = updated)
        }
        showMessage("Added ${product.name} to Returns")
    }

    fun updateReturnQty(productId: String, newQty: Long) {
        _cartState.update { state ->
            if (newQty <= 0L) {
                state.copy(returnedItems = state.returnedItems.filterNot { it.product.id == productId })
            } else {
                state.copy(
                    returnedItems = state.returnedItems.map {
                        if (it.product.id == productId) it.copy(qty = newQty) else it
                    }
                )
            }
        }
    }

    fun removeReturnItem(productId: String) {
        _cartState.update { state ->
            state.copy(returnedItems = state.returnedItems.filterNot { it.product.id == productId })
        }
    }

    fun clearCart() {
        _cartState.update {
            BillingCartState(
                loyaltyConfig = _securitySettings.value,
                lastGeneratedInvoice = it.lastGeneratedInvoice,
                lastGeneratedPdfFile = it.lastGeneratedPdfFile,
            )
        }
    }

    fun selectCustomer(customer: Customer?) {
        _cartState.update { it.copy(selectedCustomer = customer, redeemPointsEnabled = false) }
    }

    fun toggleRedeemPoints(enabled: Boolean) {
        _cartState.update { it.copy(redeemPointsEnabled = enabled) }
    }

    fun handleScannedBarcodeForBilling(code: String, products: List<Product>): Boolean {
        val normalized = code.trim()
        if (normalized.isEmpty()) return false
        val matched = products.firstOrNull {
            it.barcode.equals(normalized, ignoreCase = true) ||
                it.sku.equals(normalized, ignoreCase = true)
        }
        return if (matched != null) {
            addToCart(matched)
            showMessage("Added ${matched.name} (${matched.size})")
            true
        } else {
            showMessage("No product found with barcode $normalized")
            false
        }
    }

    fun holdCurrentBill(label: String = "") {
        val current = _cartState.value
        if (current.items.isEmpty() && current.returnedItems.isEmpty()) {
            showMessage("Cart is empty.")
            return
        }
        val resolvedLabel = label.trim().ifBlank {
            current.selectedCustomer?.name?.ifBlank { null }
                ?: current.walkInName.ifBlank { null }
                ?: "Bill (${current.itemCount} items)"
        }
        val bill = HeldBill(
            label = resolvedLabel,
            items = current.items.map { it.toInvoiceLineItem() },
            returnedItems = current.returnedItems.map { it.toInvoiceLineItem() },
            customerId = current.selectedCustomer?.id.orEmpty(),
            customerName = current.selectedCustomer?.name.orEmpty(),
            walkInName = current.walkInName,
            walkInPhone = current.walkInPhone,
            discountType = current.discountType.name,
            discountValueText = current.discountValueText,
            redeemedPoints = current.appliedRedeemedPoints,
            notes = current.notes,
            itemCount = current.itemCount + current.returnCount,
            estimatedTotal = current.totals.grandTotal,
        )
        viewModelScope.launch {
            dbService.saveHeldBill(bill).fold(
                onSuccess = {
                    clearCart()
                    showMessage("Held \"$resolvedLabel\"")
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to hold bill") },
            )
        }
    }

    fun resumeHeldBill(bill: HeldBill, products: List<Product>, customers: List<Customer>) {
        val productMap = products.associateBy { it.id }
        val restoredItems = bill.items.mapNotNull { line ->
            val p = productMap[line.productId] ?: return@mapNotNull null
            CartItem(product = p, qty = line.qty.coerceAtMost(p.stockQty.coerceAtLeast(1L)))
        }
        val restoredReturns = bill.returnedItems.mapNotNull { line ->
            val p = productMap[line.productId] ?: return@mapNotNull null
            CartItem(product = p, qty = line.qty.coerceAtLeast(1L))
        }
        val matchedCustomer = bill.customerId.takeIf { it.isNotBlank() }?.let { cid ->
            customers.firstOrNull { it.id == cid }
        }
        _cartState.value = BillingCartState(
            items = restoredItems,
            returnedItems = restoredReturns,
            selectedCustomer = matchedCustomer,
            walkInName = bill.walkInName,
            walkInPhone = bill.walkInPhone,
            discountType = DiscountType.fromRaw(bill.discountType),
            discountValueText = bill.discountValueText,
            redeemPointsEnabled = bill.redeemedPoints > 0L,
            loyaltyConfig = _securitySettings.value,
            notes = bill.notes,
            lastGeneratedInvoice = _cartState.value.lastGeneratedInvoice,
            lastGeneratedPdfFile = _cartState.value.lastGeneratedPdfFile,
        )
        viewModelScope.launch {
            dbService.deleteHeldBill(bill.id)
        }
        showMessage("Resumed \"${bill.label}\"")
    }

    fun deleteHeldBill(bill: HeldBill) {
        viewModelScope.launch {
            dbService.deleteHeldBill(bill.id)
                .onSuccess { showMessage("Discarded \"${bill.label}\"") }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to discard bill") }
        }
    }

    fun printBarcodeLabels(context: Context, items: List<LabelPrintItem>, onDone: () -> Unit) {
        if (_isPrintingLabels.value) return
        viewModelScope.launch {
            _isPrintingLabels.value = true
            val res = LabelPdfService.generateAndPrintLabels(
                context = context,
                items = items,
                profile = businessProfile.value,
            )
            _isPrintingLabels.value = false
            res.fold(
                onSuccess = {
                    showMessage("Barcode label sheet ready to print!")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to print labels") },
            )
        }
    }

    fun updateWalkInName(name: String) {
        _cartState.update { it.copy(walkInName = name) }
    }

    fun updateWalkInPhone(phone: String) {
        _cartState.update { it.copy(walkInPhone = phone) }
    }

    fun updateDiscountType(type: DiscountType) {
        _cartState.update { it.copy(discountType = type) }
    }

    fun updateDiscountValue(value: String) {
        _cartState.update { it.copy(discountValueText = value) }
    }

    fun updatePaymentMethod(method: PaymentMethod) {
        _cartState.update {
            it.copy(
                paymentMethod = method,
                amountPaidManuallyEdited = false,
                amountPaidText = "",
                cashPaidText = "",
                upiPaidText = "",
            )
        }
    }

    fun updateAmountPaid(text: String) {
        _cartState.update {
            it.copy(amountPaidText = text, amountPaidManuallyEdited = true)
        }
    }

    fun updateCashPaid(text: String) {
        _cartState.update {
            it.copy(cashPaidText = text)
        }
    }

    fun updateUpiPaid(text: String) {
        _cartState.update {
            it.copy(upiPaidText = text)
        }
    }

    fun updateInvoiceNotes(notes: String) {
        _cartState.update { it.copy(notes = notes) }
    }

    fun dismissLastInvoiceBanner() {
        _cartState.update { it.copy(lastGeneratedInvoice = null, lastGeneratedPdfFile = null) }
    }

    // --- Checkout + Automatic PDF Generation ---

    fun completeSaleAndGeneratePdf(
        context: Context,
        onComplete: (Invoice, File?) -> Unit = { _, _ -> },
    ) {
        val current = _cartState.value
        if (current.items.isEmpty() && current.returnedItems.isEmpty()) {
            showMessage("Add at least one product or returned item before creating an invoice.")
            return
        }
        if (current.isSubmitting) return

        _cartState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val result = dbService.createInvoiceAndDeductStock(
                cart = current.items,
                returnedItems = current.returnedItems,
                customer = current.selectedCustomer,
                walkInName = current.walkInName,
                walkInPhone = current.walkInPhone,
                discountType = current.discountType,
                discountValue = current.discountValue,
                paymentMethod = current.paymentMethod,
                amountPaidInput = current.resolvedAmountPaid,
                cashPaidInput = current.resolvedCashPaid,
                upiPaidInput = current.resolvedUpiPaid,
                redeemedPointsInput = current.appliedRedeemedPoints,
                loyaltyDiscountInput = current.computedLoyaltyDiscount,
                loyaltyEnabled = _securitySettings.value.loyaltyEnabled,
                spendPerPoint = _securitySettings.value.spendPerPoint,
                notes = current.notes,
            )
            result.fold(
                onSuccess = { invoice ->
                    _isGeneratingPdf.value = true
                    val pdfFile = PdfService.generateInvoicePdf(
                        context = context.applicationContext,
                        invoice = invoice,
                        profile = businessProfile.value,
                    ).getOrNull()
                    _isGeneratingPdf.value = false
                    _cartState.value = BillingCartState(
                        loyaltyConfig = _securitySettings.value,
                        lastGeneratedInvoice = invoice,
                        lastGeneratedPdfFile = pdfFile,
                    )
                    showMessage(
                        if (pdfFile != null) {
                            "Invoice ${invoice.invoiceNumber} saved & PDF generated!"
                        } else {
                            "Invoice ${invoice.invoiceNumber} saved!"
                        }
                    )
                    onComplete(invoice, pdfFile)
                },
                onFailure = { error ->
                    _cartState.update { it.copy(isSubmitting = false) }
                    showMessage(error.localizedMessage ?: "Failed to create invoice.")
                },
            )
        }
    }

    fun completeSaleAndShareCashMemo(context: Context) {
        val current = _cartState.value
        if (current.items.isEmpty() && current.returnedItems.isEmpty()) {
            showMessage("Add at least one product or returned item before creating a cash memo.")
            return
        }
        if (current.isSubmitting) return

        _cartState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val result = dbService.createInvoiceAndDeductStock(
                cart = current.items,
                returnedItems = current.returnedItems,
                customer = current.selectedCustomer,
                walkInName = current.walkInName,
                walkInPhone = current.walkInPhone,
                discountType = current.discountType,
                discountValue = current.discountValue,
                paymentMethod = current.paymentMethod,
                amountPaidInput = current.resolvedAmountPaid,
                cashPaidInput = current.resolvedCashPaid,
                upiPaidInput = current.resolvedUpiPaid,
                redeemedPointsInput = current.appliedRedeemedPoints,
                loyaltyDiscountInput = current.computedLoyaltyDiscount,
                loyaltyEnabled = _securitySettings.value.loyaltyEnabled,
                spendPerPoint = _securitySettings.value.spendPerPoint,
                notes = current.notes,
            )
            result.fold(
                onSuccess = { invoice ->
                    _isGeneratingPdf.value = true
                    val shopDetails = ShopPreferences.load(context)
                    val memoResult = PdfService.generateAndShareCashMemo(
                        context = context,
                        invoice = invoice,
                        profile = businessProfile.value,
                        shopName = shopDetails.shopName,
                        shopAddress = shopDetails.shopAddress,
                        shopPhone = shopDetails.shopPhone,
                    )
                    _isGeneratingPdf.value = false
                    _cartState.value = BillingCartState(
                        loyaltyConfig = _securitySettings.value,
                        lastGeneratedInvoice = invoice,
                        lastGeneratedPdfFile = memoResult.getOrNull(),
                    )
                    memoResult.fold(
                        onSuccess = {
                            showMessage("Cash Memo ${invoice.invoiceNumber} ready to share!")
                        },
                        onFailure = { error ->
                            showMessage("Cash Memo saved, PDF error: ${error.localizedMessage ?: "Unable to generate"}")
                        },
                    )
                },
                onFailure = { error ->
                    _cartState.update { it.copy(isSubmitting = false) }
                    showMessage(error.localizedMessage ?: "Failed to create cash memo.")
                },
            )
        }
    }

    fun finalizeAndPrintBill(context: Context) {
        val current = _cartState.value
        if (current.items.isEmpty() && current.returnedItems.isEmpty()) {
            showMessage("Add at least one product or returned item before printing a bill.")
            return
        }
        if (current.isSubmitting) return

        _cartState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val result = dbService.createInvoiceAndDeductStock(
                cart = current.items,
                returnedItems = current.returnedItems,
                customer = current.selectedCustomer,
                walkInName = current.walkInName,
                walkInPhone = current.walkInPhone,
                discountType = current.discountType,
                discountValue = current.discountValue,
                paymentMethod = current.paymentMethod,
                amountPaidInput = current.resolvedAmountPaid,
                cashPaidInput = current.resolvedCashPaid,
                upiPaidInput = current.resolvedUpiPaid,
                redeemedPointsInput = current.appliedRedeemedPoints,
                loyaltyDiscountInput = current.computedLoyaltyDiscount,
                loyaltyEnabled = _securitySettings.value.loyaltyEnabled,
                spendPerPoint = _securitySettings.value.spendPerPoint,
                notes = current.notes,
            )
            result.fold(
                onSuccess = { invoice ->
                    _isGeneratingPdf.value = true
                    val shopDetails = ShopPreferences.load(context)
                    val memoResult = PdfService.printCashMemoDirectly(
                        context = context,
                        invoice = invoice,
                        profile = businessProfile.value,
                        shopName = shopDetails.shopName,
                        shopAddress = shopDetails.shopAddress,
                        shopPhone = shopDetails.shopPhone,
                    )
                    _isGeneratingPdf.value = false
                    // Reset cart, customer name, phone, and discount for the next customer
                    _cartState.value = BillingCartState(
                        loyaltyConfig = _securitySettings.value,
                        lastGeneratedInvoice = invoice,
                        lastGeneratedPdfFile = memoResult.getOrNull(),
                    )
                    memoResult.fold(
                        onSuccess = {
                            showMessage("Bill ${invoice.invoiceNumber} saved & sent to print!")
                        },
                        onFailure = { error ->
                            showMessage("Bill saved, print error: ${error.localizedMessage ?: "Unable to print"}")
                        },
                    )
                },
                onFailure = { error ->
                    _cartState.update { it.copy(isSubmitting = false) }
                    showMessage(error.localizedMessage ?: "Failed to finalize bill.")
                },
            )
        }
    }

    fun printCashMemo(context: Context, invoice: Invoice) {
        if (_isGeneratingPdf.value) return
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            val shopDetails = ShopPreferences.load(context)
            val result = PdfService.printCashMemoDirectly(
                context = context,
                invoice = invoice,
                profile = businessProfile.value,
                shopName = shopDetails.shopName,
                shopAddress = shopDetails.shopAddress,
                shopPhone = shopDetails.shopPhone,
            )
            _isGeneratingPdf.value = false
            result.onFailure { error ->
                showMessage("Print error: ${error.localizedMessage ?: "Unable to print"}")
            }
        }
    }

    fun generateAndSharePdf(context: Context, invoice: Invoice) {
        if (_isGeneratingPdf.value) return
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            val pdfResult = PdfService.generateInvoicePdf(
                context = context.applicationContext,
                invoice = invoice,
                profile = businessProfile.value,
            )
            _isGeneratingPdf.value = false
            pdfResult.fold(
                onSuccess = { file ->
                    _cartState.update {
                        it.copy(lastGeneratedInvoice = invoice, lastGeneratedPdfFile = file)
                    }
                    PdfService.shareInvoicePdf(context, file, invoice.invoiceNumber)
                },
                onFailure = { error ->
                    showMessage("PDF error: ${error.localizedMessage ?: "Unable to generate PDF"}")
                },
            )
        }
    }

    fun generateAndShareCashMemo(context: Context, invoice: Invoice) {
        if (_isGeneratingPdf.value) return
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            val shopDetails = ShopPreferences.load(context)
            val memoResult = PdfService.generateAndShareCashMemo(
                context = context,
                invoice = invoice,
                profile = businessProfile.value,
                shopName = shopDetails.shopName,
                shopAddress = shopDetails.shopAddress,
                shopPhone = shopDetails.shopPhone,
            )
            _isGeneratingPdf.value = false
            memoResult.fold(
                onSuccess = { file ->
                    _cartState.update {
                        it.copy(lastGeneratedInvoice = invoice, lastGeneratedPdfFile = file)
                    }
                },
                onFailure = { error ->
                    showMessage("Cash Memo error: ${error.localizedMessage ?: "Unable to generate PDF"}")
                },
            )
        }
    }

    fun generateAndShareReportPdf(context: Context, summary: ReportSummary) {
        if (_isGeneratingPdf.value) return
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            val reportResult = PdfService.generateAndShareReportPdf(
                context = context,
                summary = summary,
                profile = businessProfile.value,
            )
            _isGeneratingPdf.value = false
            reportResult.onFailure { error ->
                showMessage("Report PDF error: ${error.localizedMessage ?: "Unable to generate report"}")
            }
        }
    }

    fun generateAndOpenPdf(context: Context, invoice: Invoice) {
        if (_isGeneratingPdf.value) return
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            val pdfResult = PdfService.generateInvoicePdf(
                context = context.applicationContext,
                invoice = invoice,
                profile = businessProfile.value,
            )
            _isGeneratingPdf.value = false
            pdfResult.fold(
                onSuccess = { file -> PdfService.openInvoicePdf(context, file) },
                onFailure = { error ->
                    showMessage("PDF error: ${error.localizedMessage ?: "Unable to open PDF"}")
                },
            )
        }
    }

    fun exportPdfToDestination(context: Context, invoice: Invoice, destinationUri: Uri) {
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            val pdfResult = PdfService.generateInvoicePdf(
                context = context.applicationContext,
                invoice = invoice,
                profile = businessProfile.value,
            )
            _isGeneratingPdf.value = false
            pdfResult.fold(
                onSuccess = { file ->
                    PdfService.copyPdfToUri(context.applicationContext, file, destinationUri)
                        .onSuccess { showMessage("Saved ${invoice.invoiceNumber}.pdf") }
                        .onFailure { err -> showMessage("Save failed: ${err.localizedMessage}") }
                },
                onFailure = { error ->
                    showMessage("PDF error: ${error.localizedMessage ?: "Unable to export PDF"}")
                },
            )
        }
    }

    // --- Inventory CRUD ---

    fun saveProduct(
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
    ) {
        viewModelScope.launch {
            dbService.saveProduct(
                existingId = existingId,
                name = name,
                sku = sku,
                category = category,
                unit = unit,
                costPrice = costPrice,
                sellPrice = sellPrice,
                stockQty = stockQty,
                lowStockThreshold = lowStockThreshold,
                taxRate = taxRate,
                barcode = barcode,
                size = size,
                color = color,
                imagePath = imagePath,
                notes = notes,
            ).fold(
                onSuccess = {
                    showMessage(if (existingId == null) "Product saved to local database" else "Product updated")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to save product") },
            )
        }
    }

    fun adjustStock(product: Product, delta: Long) {
        val next = (product.stockQty + delta).coerceAtLeast(0L)
        if (next == product.stockQty) return
        viewModelScope.launch {
            dbService.adjustStock(product, next)
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to update stock") }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            dbService.deleteProduct(product.id)
                .onSuccess {
                    removeFromCart(product.id)
                    showMessage("Removed ${product.name}")
                }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to delete product") }
        }
    }

    // --- Customers CRUD ---

    fun saveCustomer(
        existingId: String?,
        name: String,
        phone: String,
        email: String,
        address: String,
        taxId: String,
        dueBalance: Double,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            dbService.saveCustomer(
                existingId = existingId,
                name = name,
                phone = phone,
                email = email,
                address = address,
                taxId = taxId,
                dueBalance = dueBalance,
            ).fold(
                onSuccess = {
                    showMessage(if (existingId == null) "Customer added" else "Customer updated")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to save customer") },
            )
        }
    }

    fun settleCustomerDue(customer: Customer, amount: Double, onDone: () -> Unit) {
        viewModelScope.launch {
            dbService.settleCustomerDue(customer.id, customer.dueBalance, amount)
                .onSuccess {
                    showMessage("Payment recorded for ${customer.name}")
                    onDone()
                }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to record payment") }
        }
    }

    fun deleteCustomer(customer: Customer) {
        viewModelScope.launch {
            dbService.deleteCustomer(customer.id)
                .onSuccess { showMessage("Deleted ${customer.name}") }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to delete customer") }
        }
    }

    // --- Invoice Settlement & Deletion ---

    fun recordInvoicePayment(
        invoice: Invoice,
        paymentAmount: Double,
        paymentMethod: PaymentMethod,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            dbService.recordInvoicePayment(invoice, paymentAmount, paymentMethod)
                .onSuccess {
                    showMessage("Payment recorded on ${invoice.invoiceNumber}")
                    onDone()
                }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to update payment") }
        }
    }

    fun deleteInvoice(invoice: Invoice) {
        viewModelScope.launch {
            dbService.deleteInvoice(invoice.id)
                .onSuccess { showMessage("Deleted ${invoice.invoiceNumber}") }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to delete invoice") }
        }
    }

    // --- Business Profile ---

    fun saveBusinessProfile(
        context: Context,
        companyName: String,
        ownerName: String,
        phone: String,
        email: String,
        address: String,
        taxId: String,
        currencySymbol: String,
        invoicePrefix: String,
        defaultTaxRate: Double,
        footerNote: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            ShopPreferences.save(
                context = context,
                shopName = companyName,
                shopAddress = address,
                shopPhone = phone,
            )
            dbService.saveBusinessProfile(
                companyName = companyName,
                ownerName = ownerName,
                phone = phone,
                email = email,
                address = address,
                taxId = taxId,
                currencySymbol = currencySymbol,
                invoicePrefix = invoicePrefix,
                defaultTaxRate = defaultTaxRate,
                footerNote = footerNote,
            ).fold(
                onSuccess = {
                    showMessage("Shop details saved!")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to save profile") },
            )
        }
    }

    // --- Expenses & Staff CRUD ---

    fun saveExpense(
        existingId: String?,
        title: String,
        category: ExpenseCategory,
        amount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            dbService.saveExpense(
                existingId = existingId,
                title = title,
                category = category,
                amount = amount,
                paymentMethod = paymentMethod,
                notes = notes,
            ).fold(
                onSuccess = {
                    showMessage(if (existingId == null) "Expense added" else "Expense updated")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to save expense") },
            )
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            dbService.deleteExpense(expense.id)
                .onSuccess { showMessage("Deleted ${expense.title}") }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to delete expense") }
        }
    }

    fun saveStaffMember(
        existingId: String?,
        name: String,
        role: String,
        phone: String,
        monthlySalary: Double,
        active: Boolean,
        notes: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            dbService.saveStaffMember(
                existingId = existingId,
                name = name,
                role = role,
                phone = phone,
                monthlySalary = monthlySalary,
                active = active,
                notes = notes,
            ).fold(
                onSuccess = {
                    showMessage(if (existingId == null) "Staff member added" else "Staff updated")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to save staff member") },
            )
        }
    }

    fun recordSalaryPayment(
        staff: StaffMember,
        amount: Double,
        paymentMethod: PaymentMethod,
        paymentType: String,
        notes: String,
        logAsExpense: Boolean,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            dbService.recordSalaryPayment(
                staff = staff,
                amount = amount,
                paymentMethod = paymentMethod,
                paymentType = paymentType,
                notes = notes,
                logAsExpense = logAsExpense,
            ).fold(
                onSuccess = {
                    showMessage("$paymentType recorded for ${staff.name}")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to record payment") },
            )
        }
    }

    fun startNewMonth(staff: StaffMember) {
        viewModelScope.launch {
            dbService.startNewMonth(staff)
                .onSuccess { carryForward ->
                    val message = if (carryForward > 0.009) {
                        "New month started for ${staff.name}. Extra advance carried forward: ${String.format("%.2f", carryForward)}"
                    } else {
                        "New month started for ${staff.name}. Advance & salary reset to 0."
                    }
                    showMessage(message)
                }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to start new month") }
        }
    }

    fun deleteStaffMember(staff: StaffMember) {
        viewModelScope.launch {
            dbService.deleteStaffMember(staff.id)
                .onSuccess { showMessage("Removed ${staff.name}") }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to remove staff member") }
        }
    }

    fun updateStaffPinAndRole(
        staffId: String,
        role: AccessRole,
        newPin: String?,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            val staff = (staffState.value as? UiState.Success)?.data?.firstOrNull { it.id == staffId }
            val (hash, salt) = when {
                newPin == null -> (staff?.pinHash.orEmpty()) to (staff?.pinSalt.orEmpty())
                newPin.isBlank() -> "" to ""
                else -> {
                    val s = PinHasher.generateSalt()
                    PinHasher.hashPin(newPin.trim(), s) to s
                }
            }
            dbService.updateStaffPinAndRole(
                staffId = staffId,
                accessRole = role.name,
                pinHash = hash,
                pinSalt = salt,
            ).fold(
                onSuccess = {
                    showMessage("Staff role & PIN updated")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to update staff role") },
            )
        }
    }

    // --- Suppliers & Purchase Orders ---

    fun saveSupplier(
        existingId: String?,
        name: String,
        phone: String,
        email: String,
        address: String,
        taxId: String,
        payableBalance: Double,
        notes: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            dbService.saveSupplier(
                existingId = existingId,
                name = name,
                phone = phone,
                email = email,
                address = address,
                taxId = taxId,
                payableBalance = payableBalance,
                notes = notes,
            ).fold(
                onSuccess = {
                    showMessage(if (existingId == null) "Supplier added" else "Supplier updated")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to save supplier") },
            )
        }
    }

    fun deleteSupplier(supplier: Supplier) {
        viewModelScope.launch {
            dbService.deleteSupplier(supplier.id)
                .onSuccess { showMessage("Deleted ${supplier.name}") }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to delete supplier") }
        }
    }

    fun recordSupplierPayment(
        supplier: Supplier,
        amount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        logAsExpense: Boolean,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            dbService.recordSupplierPayment(
                supplier = supplier,
                amount = amount,
                paymentMethod = paymentMethod,
                notes = notes,
                logAsExpense = logAsExpense,
            ).fold(
                onSuccess = {
                    showMessage("Payment recorded for ${supplier.name}")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to record supplier payment") },
            )
        }
    }

    fun savePurchaseOrder(
        existingId: String?,
        supplier: Supplier,
        items: List<PurchaseOrderLineItem>,
        status: PurchaseOrderStatus,
        notes: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            dbService.savePurchaseOrder(
                existingId = existingId,
                supplier = supplier,
                items = items,
                status = status,
                notes = notes,
            ).fold(
                onSuccess = { order ->
                    showMessage("Purchase Order ${order.poNumber} saved!")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to save PO") },
            )
        }
    }

    fun receivePurchaseOrder(
        order: PurchaseOrder,
        receiveQuantities: Map<String, Long>,
        amountPaidNow: Double,
        paymentMethod: PaymentMethod,
        logAsExpense: Boolean,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            dbService.receivePurchaseOrder(
                order = order,
                receiveQuantities = receiveQuantities,
                amountPaidNow = amountPaidNow,
                paymentMethod = paymentMethod,
                logAsExpense = logAsExpense,
            ).fold(
                onSuccess = { updated ->
                    showMessage("Updated stock for ${updated.poNumber}")
                    onDone()
                },
                onFailure = { err -> showMessage(err.localizedMessage ?: "Failed to receive stock") },
            )
        }
    }

    fun deletePurchaseOrder(order: PurchaseOrder) {
        viewModelScope.launch {
            dbService.deletePurchaseOrder(order.id)
                .onSuccess { showMessage("Deleted ${order.poNumber}") }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Failed to delete PO") }
        }
    }

    // --- AI Business Insights (Firebase AI Logic) ---

    fun generateAiInsights() {
        val products = (productsState.value as? UiState.Success)?.data.orEmpty()
        val invoices = (invoicesState.value as? UiState.Success)?.data.orEmpty()
        val expenses = (expensesState.value as? UiState.Success)?.data.orEmpty()
        val customers = (customersState.value as? UiState.Success)?.data.orEmpty()
        val currency = businessProfile.value?.currencySymbol?.ifBlank { "₹" } ?: "₹"

        _aiInsightsState.value = AiInsightsUiState.Loading
        viewModelScope.launch {
            try {
                val report = aiService.analyzeStore(
                    products = products,
                    invoices = invoices,
                    expenses = expenses,
                    customers = customers,
                    currencySymbol = currency,
                )
                _aiInsightsState.value = AiInsightsUiState.Success(report)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AI insights generation failed", e)
                _aiInsightsState.value = AiInsightsUiState.Error(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not generate insights right now. Check internet connection and try again."
                )
            }
        }
    }

    private companion object {
        const val TAG = "StoreViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
