package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToLong

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class DiscountType(val label: String) {
    FLAT("Flat"),
    PERCENT("%");

    companion object {
        fun fromRaw(raw: String): DiscountType =
            entries.firstOrNull { it.name == raw } ?: FLAT
    }
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    CARD("Card"),
    UPI("UPI"),
    SPLIT("Split"),
    CREDIT("Credit");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class InvoiceStatus(val label: String) {
    PAID("Paid"),
    PARTIAL("Partial"),
    DUE("Due");

    companion object {
        fun fromRaw(raw: String): InvoiceStatus =
            entries.firstOrNull { it.name == raw } ?: DUE
    }
}

enum class InventoryChangeType(val label: String) {
    INITIAL("Initial Stock"),
    RESTOCK("Restock"),
    SALE("Sale"),
    RETURN("Return"),
    ADJUSTMENT("Adjustment");

    companion object {
        fun fromRaw(raw: String): InventoryChangeType =
            entries.firstOrNull { it.name == raw } ?: ADJUSTMENT
    }
}

@Entity(tableName = "products")
data class Product(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val sku: String = "",
    val category: String = "General",
    val unit: String = "pcs",
    val costPrice: Double = 0.0,
    val sellPrice: Double = 0.0,
    val stockQty: Long = 0L,
    val lowStockThreshold: Long = 5L,
    val taxRate: Double = 0.0,
    val barcode: String = "",
    val size: String = "",
    val color: String = "",
    val imagePath: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val stockValue: Double get() = sellPrice * stockQty
    val costValue: Double get() = costPrice * stockQty
    val profitMarginPercent: Double
        get() = if (sellPrice > 0.0) ((sellPrice - costPrice) / sellPrice) * 100.0 else 0.0
    val lowStockAlert: Boolean get() = stockQty <= lowStockThreshold
    val outOfStock: Boolean get() = stockQty <= 0L
}

@Entity(tableName = "inventory_logs")
data class InventoryLog(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val productId: String = "",
    val productName: String = "",
    val changeType: String = InventoryChangeType.ADJUSTMENT.name,
    val deltaQty: Long = 0L,
    val resultingQty: Long = 0L,
    val referenceNote: String = "",
    val timestamp: Long = System.currentTimeMillis(),
) {
    val parsedType: InventoryChangeType get() = InventoryChangeType.fromRaw(changeType)
    val formattedDate: String
        get() = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(timestamp))
}

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val taxId: String = "",
    val totalSpent: Double = 0.0,
    val dueBalance: Double = 0.0,
    val invoiceCount: Long = 0L,
    val loyaltyPoints: Long = 0L,
    val lifetimePointsEarned: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class InvoiceLineItem(
    val productId: String = "",
    val name: String = "",
    val sku: String = "",
    val unit: String = "pcs",
    val size: String = "",
    val color: String = "",
    val qty: Long = 1L,
    val unitPrice: Double = 0.0,
    val taxRate: Double = 0.0,
    val lineSubtotal: Double = 0.0,
    val lineTax: Double = 0.0,
    val lineTotal: Double = 0.0,
) {
    val formattedSizeColor: String
        get() = when {
            size.isNotBlank() && color.isNotBlank() -> "Given Size: $size  |  Color: $color"
            size.isNotBlank() -> "Given Size: $size"
            color.isNotBlank() -> "Color: $color"
            else -> ""
        }
}

@Entity(tableName = "invoices")
data class Invoice(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "Walk-in Customer",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val customerAddress: String = "",
    val customerTaxId: String = "",
    val items: List<InvoiceLineItem> = emptyList(),
    val returnedItems: List<InvoiceLineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discountType: String = DiscountType.FLAT.name,
    val discountValue: Double = 0.0,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val returnAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val amountPaid: Double = 0.0,
    val cashPaid: Double = 0.0,
    val upiPaid: Double = 0.0,
    val balanceDue: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val status: String = InvoiceStatus.PAID.name,
    val redeemedPoints: Long = 0L,
    val loyaltyDiscount: Double = 0.0,
    val pointsEarned: Long = 0L,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val parsedDiscountType: DiscountType get() = DiscountType.fromRaw(discountType)
    val parsedPaymentMethod: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val parsedStatus: InvoiceStatus get() = InvoiceStatus.fromRaw(status)
    val resolvedCashPaid: Double
        get() = when {
            cashPaid > 0.009 || upiPaid > 0.009 -> cashPaid
            parsedPaymentMethod == PaymentMethod.CASH && amountPaid > 0.009 -> amountPaid
            else -> 0.0
        }
    val resolvedUpiPaid: Double
        get() = when {
            cashPaid > 0.009 || upiPaid > 0.009 -> upiPaid
            parsedPaymentMethod == PaymentMethod.UPI && amountPaid > 0.009 -> amountPaid
            else -> 0.0
        }
    val formattedDate: String
        get() = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(createdAt))
    val formattedShortDate: String
        get() = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(createdAt))
}

@Entity(tableName = "business_profile")
data class BusinessProfile(
    @PrimaryKey val id: String = PROFILE_ID,
    val companyName: String = "My Retail Store",
    val ownerName: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val taxId: String = "",
    val currencySymbol: String = "$",
    val invoicePrefix: String = "INV",
    val defaultTaxRate: Double = 0.0,
    val footerNote: String = "Thank you for your business!",
    val nextInvoiceSeq: Long = 1L,
    val nextPoSeq: Long = 1L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val PROFILE_ID = "default_profile"
    }
}

enum class ExpenseCategory(val label: String) {
    RENT("Rent"),
    UTILITIES("Utilities"),
    SUPPLIES("Supplies"),
    SALARY("Salary"),
    TRANSPORT("Transport"),
    MAINTENANCE("Maintenance"),
    MARKETING("Marketing"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val category: String = ExpenseCategory.OTHER.name,
    val amount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val dateMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val parsedCategory: ExpenseCategory get() = ExpenseCategory.fromRaw(category)
    val parsedPaymentMethod: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val formattedDate: String
        get() = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(dateMillis))
}

@Entity(tableName = "staff_members")
data class StaffMember(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val role: String = "Staff",
    val phone: String = "",
    val monthlySalary: Double = 0.0,
    val advanceTaken: Double = 0.0,
    val salaryPaid: Double = 0.0,
    val totalPaid: Double = 0.0,
    val active: Boolean = true,
    val accessRole: String = "CASHIER",
    val pinHash: String = "",
    val pinSalt: String = "",
    val joinedAt: Long = System.currentTimeMillis(),
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val totalMonthPaid: Double get() = (salaryPaid + advanceTaken).roundMoney()
    val balance: Double get() = (monthlySalary - totalMonthPaid).roundMoney()
    val isOverpaid: Boolean get() = balance < -0.009
    val hasPin: Boolean get() = pinHash.isNotBlank() && pinSalt.isNotBlank()
}

@Entity(tableName = "salary_payments")
data class SalaryPayment(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val staffId: String = "",
    val staffName: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val paymentType: String = "Salary",
    val dateMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val parsedPaymentMethod: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val formattedDate: String
        get() = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(dateMillis))
}

data class CartItem(
    val product: Product,
    val qty: Long = 1L,
) {
    val lineSubtotal: Double get() = (product.sellPrice * qty).roundMoney()
    val lineTax: Double get() = (lineSubtotal * (product.taxRate / 100.0)).roundMoney()
    val lineTotal: Double get() = (lineSubtotal + lineTax).roundMoney()

    fun toInvoiceLineItem(): InvoiceLineItem = InvoiceLineItem(
        productId = product.id,
        name = product.name,
        sku = product.sku,
        unit = product.unit,
        size = product.size,
        color = product.color,
        qty = qty,
        unitPrice = product.sellPrice.roundMoney(),
        taxRate = product.taxRate.roundMoney(),
        lineSubtotal = lineSubtotal,
        lineTax = lineTax,
        lineTotal = lineTotal,
    )
}

data class BillTotals(
    val subtotal: Double,
    val discountAmount: Double,
    val loyaltyDiscount: Double = 0.0,
    val taxAmount: Double,
    val returnAmount: Double = 0.0,
    val netPayable: Double = 0.0,
    val grandTotal: Double,
)

fun calculateBillTotals(
    cart: List<CartItem>,
    discountType: DiscountType,
    discountValue: Double,
    returnedItems: List<CartItem> = emptyList(),
    loyaltyDiscountInput: Double = 0.0,
): BillTotals {
    val subtotal = cart.sumOf { it.lineSubtotal }.roundMoney()
    val rawDiscount = when (discountType) {
        DiscountType.FLAT -> discountValue.coerceAtLeast(0.0)
        DiscountType.PERCENT -> subtotal * (discountValue.coerceIn(0.0, 100.0) / 100.0)
    }
    val discountAmount = rawDiscount.coerceAtMost(subtotal).roundMoney()
    val discountFactor = if (subtotal > 0.0) max(0.0, (subtotal - discountAmount) / subtotal) else 1.0
    val taxAmount = cart.sumOf { it.lineTax * discountFactor }.roundMoney()
    val returnAmount = returnedItems.sumOf { it.lineTotal }.roundMoney()
    val preLoyaltyNet = (subtotal - discountAmount + taxAmount - returnAmount).roundMoney()
    val appliedLoyalty = if (preLoyaltyNet > 0.0) {
        loyaltyDiscountInput.coerceIn(0.0, preLoyaltyNet).roundMoney()
    } else {
        0.0
    }
    // Net Total = Naya Bill - Discount (+ Tax) - Return Amount - Loyalty Redemption
    val netPayable = (preLoyaltyNet - appliedLoyalty).roundMoney()
    val grandTotal = max(0.0, netPayable).roundMoney()
    return BillTotals(
        subtotal = subtotal,
        discountAmount = discountAmount,
        loyaltyDiscount = appliedLoyalty,
        taxAmount = taxAmount,
        returnAmount = returnAmount,
        netPayable = netPayable,
        grandTotal = grandTotal,
    )
}

fun Double.roundMoney(): Double = (this * 100.0).roundToLong() / 100.0

fun formatMoney(amount: Double, currencySymbol: String = "$"): String {
    val nf = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return "$currencySymbol${nf.format(amount.roundMoney())}"
}

fun formatInvoiceNumber(prefix: String, sequence: Long): String {
    val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())
    val safePrefix = prefix.trim().uppercase(Locale.getDefault()).ifBlank { "INV" }
    return "$safePrefix-$year-${sequence.toString().padStart(4, '0')}"
}

val DefaultProductCategories = listOf(
    "General",
    "Cloths",
    "Groceries",
    "Beverages",
    "Electronics",
    "Apparel",
    "Home & Living",
    "Health & Care",
    "Stationery",
)

val DefaultUnits = listOf("pcs", "kg", "g", "L", "box", "pack", "set", "m")

@Entity(tableName = "held_bills")
data class HeldBill(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val label: String = "Held Bill",
    val items: List<InvoiceLineItem> = emptyList(),
    val returnedItems: List<InvoiceLineItem> = emptyList(),
    val customerId: String = "",
    val customerName: String = "",
    val walkInName: String = "",
    val walkInPhone: String = "",
    val discountType: String = DiscountType.FLAT.name,
    val discountValueText: String = "",
    val redeemedPoints: Long = 0L,
    val notes: String = "",
    val itemCount: Long = 0L,
    val estimatedTotal: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val formattedTime: String
        get() = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(updatedAt))
}

@Entity(tableName = "loyalty_transactions")
data class LoyaltyTransaction(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val customerId: String = "",
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val type: String = "EARN", // EARN, REDEEM, ADJUST
    val pointsDelta: Long = 0L,
    val balanceAfter: Long = 0L,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
) {
    val formattedDate: String
        get() = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(timestamp))
}

enum class PurchaseOrderStatus(val label: String) {
    DRAFT("Draft"),
    ORDERED("Ordered"),
    PARTIAL("Partial"),
    RECEIVED("Received"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): PurchaseOrderStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

data class PurchaseOrderLineItem(
    val productId: String = "",
    val name: String = "",
    val size: String = "",
    val color: String = "",
    val orderedQty: Long = 1L,
    val receivedQty: Long = 0L,
    val unitCost: Double = 0.0,
) {
    val lineTotal: Double get() = (orderedQty * unitCost).roundMoney()
    val pendingQty: Long get() = (orderedQty - receivedQty).coerceAtLeast(0L)
}

@Entity(tableName = "suppliers")
data class Supplier(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val taxId: String = "",
    val payableBalance: Double = 0.0,
    val totalPurchased: Double = 0.0,
    val notes: String = "",
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "purchase_orders")
data class PurchaseOrder(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val poNumber: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val status: String = PurchaseOrderStatus.DRAFT.name,
    val items: List<PurchaseOrderLineItem> = emptyList(),
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val parsedStatus: PurchaseOrderStatus get() = PurchaseOrderStatus.fromRaw(status)
    val balanceDue: Double get() = (totalAmount - paidAmount).coerceAtLeast(0.0).roundMoney()
    val formattedDate: String
        get() = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(createdAt))
}

@Entity(tableName = "supplier_payments")
data class SupplierPayment(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val supplierId: String = "",
    val supplierName: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val notes: String = "",
    val dateMillis: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
) {
    val parsedPaymentMethod: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val formattedDate: String
        get() = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(dateMillis))
}

fun formatPoNumber(sequence: Long): String {
    val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())
    return "PO-$year-${sequence.toString().padStart(4, '0')}"
}

fun generateStoreBarcode(seed: String = UUID.randomUUID().toString()): String {
    val digits = seed.replace(Regex("[^0-9]"), "")
    val hashPart = kotlin.math.abs(seed.hashCode()).toString().padStart(8, '0').takeLast(8)
    val suffix = (digits + hashPart).take(8)
    return "BS$suffix"
}
