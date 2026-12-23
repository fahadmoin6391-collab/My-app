package com.example.data

import androidx.room.withTransaction
import com.example.data.local.BillStockDatabase
import com.example.data.model.BusinessProfile
import com.example.data.model.CartItem
import com.example.data.model.Customer
import com.example.data.model.DiscountType
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.HeldBill
import com.example.data.model.InventoryChangeType
import com.example.data.model.InventoryLog
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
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
import com.example.data.model.calculateBillTotals
import com.example.data.model.formatInvoiceNumber
import com.example.data.model.formatPoNumber
import com.example.data.model.roundMoney
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

/**
 * Complete local SQLite database service (db_service equivalent) backed by Room.
 * Handles reactive reads and transactional CRUD across products, inventory logs,
 * customers, billing invoices, and company invoice profile settings.
 */
class DbService(
    private val db: BillStockDatabase,
) {
    private val productDao = db.productDao()
    private val inventoryLogDao = db.inventoryLogDao()
    private val customerDao = db.customerDao()
    private val invoiceDao = db.invoiceDao()
    private val profileDao = db.businessProfileDao()
    private val expenseDao = db.expenseDao()
    private val staffDao = db.staffMemberDao()
    private val salaryPaymentDao = db.salaryPaymentDao()
    private val heldBillDao = db.heldBillDao()
    private val loyaltyTxDao = db.loyaltyTransactionDao()
    private val supplierDao = db.supplierDao()
    private val purchaseOrderDao = db.purchaseOrderDao()
    private val supplierPaymentDao = db.supplierPaymentDao()

    // --- Reactive Streams ---

    fun observeProducts(): Flow<List<Product>> = productDao.observeAll()

    fun observeInventoryLogs(): Flow<List<InventoryLog>> = inventoryLogDao.observeRecent()

    fun observeCustomers(): Flow<List<Customer>> = customerDao.observeAll()

    fun observeInvoices(): Flow<List<Invoice>> = invoiceDao.observeAll()

    fun observeBusinessProfile(): Flow<BusinessProfile?> = profileDao.observe()

    fun observeExpenses(): Flow<List<Expense>> = expenseDao.observeAll()

    fun observeStaff(): Flow<List<StaffMember>> = staffDao.observeAll()

    fun observeSalaryPayments(): Flow<List<SalaryPayment>> = salaryPaymentDao.observeAll()

    fun observeHeldBills(): Flow<List<HeldBill>> = heldBillDao.observeAll()

    fun observeLoyaltyTransactions(): Flow<List<LoyaltyTransaction>> = loyaltyTxDao.observeRecent()

    fun observeSuppliers(): Flow<List<Supplier>> = supplierDao.observeAll()

    fun observePurchaseOrders(): Flow<List<PurchaseOrder>> = purchaseOrderDao.observeAll()

    fun observeSupplierPayments(): Flow<List<SupplierPayment>> = supplierPaymentDao.observeAll()

    suspend fun findProductByBarcode(barcode: String): Product? =
        productDao.getByBarcode(barcode.trim())

    // --- Products & Inventory CRUD ---

    suspend fun saveProduct(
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
        imagePath: String = "",
        notes: String,
    ): Result<String> = try {
        val cleanName = name.trim()
        val cleanSize = size.trim()
        val cleanColor = color.trim()
        val cleanCategory = category.trim().ifBlank { "General" }
        val cleanUnit = unit.trim().ifBlank { "pcs" }
        require(cleanName.length in 1..120) { "Product name must be 1–120 characters." }
        require(cleanSize.isNotEmpty() && cleanColor.isNotEmpty()) { "Size aur Color bharna zaroori hai!" }
        require(costPrice >= 0.0) { "Cost price cannot be negative." }
        require(sellPrice >= 0.0) { "Selling price cannot be negative." }
        require(stockQty >= 0L) { "Stock quantity cannot be negative." }
        require(lowStockThreshold >= 0L) { "Low-stock alert cannot be negative." }
        require(taxRate in 0.0..100.0) { "Tax rate must be between 0% and 100%." }

        val now = System.currentTimeMillis()
        val id = db.withTransaction {
            if (existingId.isNullOrBlank()) {
                val product = Product(
                    id = UUID.randomUUID().toString(),
                    name = cleanName,
                    sku = sku.trim().take(64),
                    category = cleanCategory.take(60),
                    unit = cleanUnit.take(24),
                    costPrice = costPrice.roundMoney(),
                    sellPrice = sellPrice.roundMoney(),
                    stockQty = stockQty,
                    lowStockThreshold = lowStockThreshold,
                    taxRate = taxRate.roundMoney(),
                    barcode = barcode.trim().take(64),
                    size = cleanSize.take(40),
                    color = cleanColor.take(40),
                    imagePath = imagePath.trim(),
                    notes = notes.trim().take(300),
                    createdAt = now,
                    updatedAt = now,
                )
                productDao.upsert(product)
                if (stockQty > 0L) {
                    inventoryLogDao.insert(
                        InventoryLog(
                            productId = product.id,
                            productName = product.name,
                            changeType = InventoryChangeType.INITIAL.name,
                            deltaQty = stockQty,
                            resultingQty = stockQty,
                            referenceNote = "Opening stock added",
                            timestamp = now,
                        )
                    )
                }
                product.id
            } else {
                val existing = productDao.getById(existingId)
                val updated = Product(
                    id = existingId,
                    name = cleanName,
                    sku = sku.trim().take(64),
                    category = cleanCategory.take(60),
                    unit = cleanUnit.take(24),
                    costPrice = costPrice.roundMoney(),
                    sellPrice = sellPrice.roundMoney(),
                    stockQty = stockQty,
                    lowStockThreshold = lowStockThreshold,
                    taxRate = taxRate.roundMoney(),
                    barcode = barcode.trim().take(64),
                    size = cleanSize.take(40),
                    color = cleanColor.take(40),
                    imagePath = imagePath.trim(),
                    notes = notes.trim().take(300),
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                )
                productDao.upsert(updated)
                val delta = stockQty - (existing?.stockQty ?: 0L)
                if (delta != 0L) {
                    inventoryLogDao.insert(
                        InventoryLog(
                            productId = updated.id,
                            productName = updated.name,
                            changeType = if (delta > 0L) {
                                InventoryChangeType.RESTOCK.name
                            } else {
                                InventoryChangeType.ADJUSTMENT.name
                            },
                            deltaQty = delta,
                            resultingQty = stockQty,
                            referenceNote = "Edited via inventory form",
                            timestamp = now,
                        )
                    )
                }
                existingId
            }
        }
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun adjustStock(product: Product, newQty: Long, note: String = "Quick adjustment"): Result<Unit> = try {
        val clamped = newQty.coerceAtLeast(0L)
        val delta = clamped - product.stockQty
        if (delta != 0L) {
            val now = System.currentTimeMillis()
            db.withTransaction {
                productDao.updateStock(product.id, clamped, now)
                inventoryLogDao.insert(
                    InventoryLog(
                        productId = product.id,
                        productName = product.name,
                        changeType = if (delta > 0L) {
                            InventoryChangeType.RESTOCK.name
                        } else {
                            InventoryChangeType.ADJUSTMENT.name
                        },
                        deltaQty = delta,
                        resultingQty = clamped,
                        referenceNote = note,
                        timestamp = now,
                    )
                )
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteProduct(productId: String): Result<Unit> = try {
        db.withTransaction {
            inventoryLogDao.deleteForProduct(productId)
            productDao.deleteById(productId)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- Customers CRUD ---

    suspend fun saveCustomer(
        existingId: String?,
        name: String,
        phone: String,
        email: String,
        address: String,
        taxId: String,
        dueBalance: Double,
    ): Result<String> = try {
        val cleanName = name.trim()
        require(cleanName.length in 1..120) { "Customer name must be 1–120 characters." }
        require(dueBalance >= 0.0) { "Due balance cannot be negative." }

        val now = System.currentTimeMillis()
        val id = db.withTransaction {
            if (existingId.isNullOrBlank()) {
                val customer = Customer(
                    id = UUID.randomUUID().toString(),
                    name = cleanName,
                    phone = phone.trim().take(40),
                    email = email.trim().take(120),
                    address = address.trim().take(300),
                    taxId = taxId.trim().take(64),
                    totalSpent = 0.0,
                    dueBalance = dueBalance.roundMoney(),
                    invoiceCount = 0L,
                    createdAt = now,
                    updatedAt = now,
                )
                customerDao.upsert(customer)
                customer.id
            } else {
                val existing = customerDao.getById(existingId)
                val updated = Customer(
                    id = existingId,
                    name = cleanName,
                    phone = phone.trim().take(40),
                    email = email.trim().take(120),
                    address = address.trim().take(300),
                    taxId = taxId.trim().take(64),
                    totalSpent = existing?.totalSpent ?: 0.0,
                    dueBalance = dueBalance.roundMoney(),
                    invoiceCount = existing?.invoiceCount ?: 0L,
                    loyaltyPoints = existing?.loyaltyPoints ?: 0L,
                    lifetimePointsEarned = existing?.lifetimePointsEarned ?: 0L,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                )
                customerDao.upsert(updated)
                existingId
            }
        }
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveOrUpdateLoyalCustomer(
        name: String,
        phone: String,
        billAmount: Double,
        isUdhaar: Boolean,
    ): Result<Customer?> = try {
        val cleanPhone = phone.trim().take(40)
        if (cleanPhone.isEmpty()) return Result.success(null)
        val cleanName = name.trim().ifBlank { "Customer" }.take(120)
        val now = System.currentTimeMillis()
        val saved = db.withTransaction {
            val existing = customerDao.getByPhone(cleanPhone)
            val addedDue = if (isUdhaar) billAmount.coerceAtLeast(0.0).roundMoney() else 0.0
            if (existing != null) {
                customerDao.applyInvoiceDelta(
                    customerId = existing.id,
                    addedSpend = billAmount.coerceAtLeast(0.0).roundMoney(),
                    dueDelta = addedDue,
                    invoiceDelta = 1L,
                    updatedAt = now,
                )
                customerDao.getById(existing.id)
            } else {
                val created = Customer(
                    id = UUID.randomUUID().toString(),
                    name = cleanName,
                    phone = cleanPhone,
                    totalSpent = billAmount.coerceAtLeast(0.0).roundMoney(),
                    dueBalance = addedDue,
                    invoiceCount = 1L,
                    createdAt = now,
                    updatedAt = now,
                )
                customerDao.upsert(created)
                created
            }
        }
        Result.success(saved)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun settleCustomerDue(customerId: String, currentDue: Double, paymentAmount: Double): Result<Unit> = try {
        require(paymentAmount > 0.0) { "Payment amount must be greater than zero." }
        val updatedDue = (currentDue - paymentAmount).coerceAtLeast(0.0).roundMoney()
        customerDao.updateDueBalance(customerId, updatedDue, System.currentTimeMillis())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteCustomer(customerId: String): Result<Unit> = try {
        customerDao.deleteById(customerId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- Business Profile Settings ---

    suspend fun saveBusinessProfile(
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
    ): Result<Unit> = try {
        val cleanCompany = companyName.trim()
        require(cleanCompany.length in 1..120) { "Company name must be 1–120 characters." }
        require(defaultTaxRate in 0.0..100.0) { "Default tax rate must be between 0% and 100%." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = profileDao.get()
            profileDao.upsert(
                BusinessProfile(
                    id = BusinessProfile.PROFILE_ID,
                    companyName = cleanCompany,
                    ownerName = ownerName.trim().take(120),
                    phone = phone.trim().take(40),
                    email = email.trim().take(120),
                    address = address.trim().take(300),
                    taxId = taxId.trim().take(64),
                    currencySymbol = currencySymbol.trim().ifBlank { "$" }.take(8),
                    invoicePrefix = invoicePrefix.trim().uppercase().ifBlank { "INV" }.take(16),
                    defaultTaxRate = defaultTaxRate.roundMoney(),
                    footerNote = footerNote.trim().take(300),
                    nextInvoiceSeq = existing?.nextInvoiceSeq?.coerceAtLeast(1L) ?: 1L,
                    nextPoSeq = existing?.nextPoSeq?.coerceAtLeast(1L) ?: 1L,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                )
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- Atomic Billing Checkout Transaction ---

    suspend fun createInvoiceAndDeductStock(
        cart: List<CartItem>,
        returnedItems: List<CartItem> = emptyList(),
        customer: Customer?,
        walkInName: String,
        walkInPhone: String = "",
        discountType: DiscountType,
        discountValue: Double,
        paymentMethod: PaymentMethod,
        amountPaidInput: Double,
        cashPaidInput: Double = 0.0,
        upiPaidInput: Double = 0.0,
        redeemedPointsInput: Long = 0L,
        loyaltyDiscountInput: Double = 0.0,
        loyaltyEnabled: Boolean = true,
        spendPerPoint: Double = 100.0,
        notes: String,
    ): Result<Invoice> = try {
        require(cart.isNotEmpty() || returnedItems.isNotEmpty()) {
            "Add at least one product or returned item to the bill."
        }
        val now = System.currentTimeMillis()

        val createdInvoice = db.withTransaction {
            // Re-read authoritative stock from SQLite inside the transaction for sold items
            for (item in cart) {
                val fresh = productDao.getById(item.product.id)
                    ?: error("${item.product.name} is no longer in inventory.")
                require(item.qty >= 1L) { "Quantity for ${fresh.name} must be at least 1." }
                require(item.qty <= fresh.stockQty) {
                    "Only ${fresh.stockQty} ${fresh.unit} left in stock for ${fresh.name}."
                }
            }

            val profile = profileDao.get() ?: BusinessProfile(createdAt = now, updatedAt = now)
            val seq = profile.nextInvoiceSeq.coerceAtLeast(1L)
            val invoiceNumber = formatInvoiceNumber(profile.invoicePrefix, seq)

            val totals = calculateBillTotals(
                cart = cart,
                discountType = discountType,
                discountValue = discountValue,
                returnedItems = returnedItems,
                loyaltyDiscountInput = loyaltyDiscountInput,
            )
            val resolvedCashPaid: Double
            val resolvedUpiPaid: Double
            val paid: Double
            when (paymentMethod) {
                PaymentMethod.SPLIT -> {
                    val c = cashPaidInput.coerceAtLeast(0.0).roundMoney()
                    val u = upiPaidInput.coerceAtLeast(0.0).roundMoney()
                    paid = (c + u).coerceIn(0.0, totals.grandTotal).roundMoney()
                    resolvedCashPaid = c.coerceAtMost(paid).roundMoney()
                    resolvedUpiPaid = (paid - resolvedCashPaid).coerceAtLeast(0.0).roundMoney()
                }
                PaymentMethod.CASH -> {
                    paid = amountPaidInput.coerceIn(0.0, totals.grandTotal).roundMoney()
                    resolvedCashPaid = paid
                    resolvedUpiPaid = 0.0
                }
                PaymentMethod.UPI -> {
                    paid = amountPaidInput.coerceIn(0.0, totals.grandTotal).roundMoney()
                    resolvedCashPaid = 0.0
                    resolvedUpiPaid = paid
                }
                PaymentMethod.CREDIT -> {
                    val c = cashPaidInput.coerceAtLeast(0.0).roundMoney()
                    val u = upiPaidInput.coerceAtLeast(0.0).roundMoney()
                    val combined = if (c > 0.0 || u > 0.0) c + u else amountPaidInput
                    paid = combined.coerceIn(0.0, totals.grandTotal).roundMoney()
                    resolvedCashPaid = c.coerceAtMost(paid).roundMoney()
                    resolvedUpiPaid = u.coerceAtMost((paid - resolvedCashPaid).coerceAtLeast(0.0)).roundMoney()
                }
                PaymentMethod.CARD -> {
                    paid = amountPaidInput.coerceIn(0.0, totals.grandTotal).roundMoney()
                    resolvedCashPaid = 0.0
                    resolvedUpiPaid = 0.0
                }
            }
            val balanceDue = (totals.grandTotal - paid).coerceAtLeast(0.0).roundMoney()
            val status = when {
                balanceDue <= 0.009 -> InvoiceStatus.PAID
                paid > 0.0 -> InvoiceStatus.PARTIAL
                else -> InvoiceStatus.DUE
            }
            val resolvedCustomerName = customer?.name?.trim()?.ifBlank { null }
                ?: walkInName.trim().ifBlank { "Walk-in Customer" }
            val resolvedCustomerPhone = customer?.phone?.trim()?.ifBlank { null }
                ?: walkInPhone.trim().take(40)

            // Match or create loyal customer automatically when phone is provided for walk-in bills
            val linkedCustomerId = when {
                customer != null && customer.id.isNotBlank() -> {
                    customerDao.applyInvoiceDelta(
                        customerId = customer.id,
                        addedSpend = totals.grandTotal,
                        dueDelta = balanceDue,
                        invoiceDelta = 1L,
                        updatedAt = now,
                    )
                    customer.id
                }
                resolvedCustomerPhone.isNotBlank() -> {
                    val existingByPhone = customerDao.getByPhone(resolvedCustomerPhone)
                    if (existingByPhone != null) {
                        customerDao.applyInvoiceDelta(
                            customerId = existingByPhone.id,
                            addedSpend = totals.grandTotal,
                            dueDelta = balanceDue,
                            invoiceDelta = 1L,
                            updatedAt = now,
                        )
                        existingByPhone.id
                    } else {
                        val loyal = Customer(
                            id = UUID.randomUUID().toString(),
                            name = resolvedCustomerName.take(120),
                            phone = resolvedCustomerPhone,
                            totalSpent = totals.grandTotal,
                            dueBalance = balanceDue,
                            invoiceCount = 1L,
                            createdAt = now,
                            updatedAt = now,
                        )
                        customerDao.upsert(loyal)
                        loyal.id
                    }
                }
                else -> ""
            }

            val pointsEarned = if (loyaltyEnabled && linkedCustomerId.isNotBlank() && paid > 0.0 && spendPerPoint >= 1.0) {
                (paid / spendPerPoint).toLong().coerceAtLeast(0L)
            } else {
                0L
            }
            val safeRedeemed = if (linkedCustomerId.isNotBlank() && totals.loyaltyDiscount > 0.0) {
                redeemedPointsInput.coerceAtLeast(0L)
            } else {
                0L
            }

            val invoice = Invoice(
                id = UUID.randomUUID().toString(),
                invoiceNumber = invoiceNumber,
                customerId = linkedCustomerId,
                customerName = resolvedCustomerName.take(120),
                customerPhone = resolvedCustomerPhone,
                customerEmail = customer?.email.orEmpty(),
                customerAddress = customer?.address.orEmpty(),
                customerTaxId = customer?.taxId.orEmpty(),
                items = cart.map { it.toInvoiceLineItem() },
                returnedItems = returnedItems.map { it.toInvoiceLineItem() },
                subtotal = totals.subtotal,
                discountType = discountType.name,
                discountValue = discountValue.coerceAtLeast(0.0).roundMoney(),
                discountAmount = totals.discountAmount,
                taxAmount = totals.taxAmount,
                returnAmount = totals.returnAmount,
                grandTotal = totals.grandTotal,
                amountPaid = paid,
                cashPaid = resolvedCashPaid,
                upiPaid = resolvedUpiPaid,
                balanceDue = balanceDue,
                paymentMethod = paymentMethod.name,
                status = status.name,
                redeemedPoints = safeRedeemed,
                loyaltyDiscount = totals.loyaltyDiscount,
                pointsEarned = pointsEarned,
                notes = notes.trim().take(500),
                createdAt = now,
                updatedAt = now,
            )
            invoiceDao.upsert(invoice)

            if (linkedCustomerId.isNotBlank() && (safeRedeemed > 0L || pointsEarned > 0L)) {
                val custBefore = customerDao.getById(linkedCustomerId)
                val currentPts = custBefore?.loyaltyPoints ?: 0L
                val afterRedeem = (currentPts - safeRedeemed).coerceAtLeast(0L)
                if (safeRedeemed > 0L) {
                    loyaltyTxDao.insert(
                        LoyaltyTransaction(
                            customerId = linkedCustomerId,
                            invoiceId = invoice.id,
                            invoiceNumber = invoiceNumber,
                            type = "REDEEM",
                            pointsDelta = -safeRedeemed,
                            balanceAfter = afterRedeem,
                            note = "Redeemed on $invoiceNumber",
                            timestamp = now,
                        )
                    )
                }
                val afterEarn = afterRedeem + pointsEarned
                if (pointsEarned > 0L) {
                    loyaltyTxDao.insert(
                        LoyaltyTransaction(
                            customerId = linkedCustomerId,
                            invoiceId = invoice.id,
                            invoiceNumber = invoiceNumber,
                            type = "EARN",
                            pointsDelta = pointsEarned,
                            balanceAfter = afterEarn,
                            note = "Earned on $invoiceNumber",
                            timestamp = now + 1L,
                        )
                    )
                }
                customerDao.applyLoyaltyDelta(
                    customerId = linkedCustomerId,
                    pointsDelta = pointsEarned - safeRedeemed,
                    earnedDelta = pointsEarned,
                    updatedAt = now,
                )
            }

            // Deduct sold stock, restore returned stock, and record audit logs
            val logs = mutableListOf<InventoryLog>()
            for (item in cart) {
                val fresh = productDao.getById(item.product.id)!!
                val remaining = (fresh.stockQty - item.qty).coerceAtLeast(0L)
                productDao.decrementStock(item.product.id, item.qty, now)
                logs.add(
                    InventoryLog(
                        productId = fresh.id,
                        productName = fresh.name,
                        changeType = InventoryChangeType.SALE.name,
                        deltaQty = -item.qty,
                        resultingQty = remaining,
                        referenceNote = "Invoice $invoiceNumber",
                        timestamp = now,
                    )
                )
            }
            for (ret in returnedItems) {
                val fresh = productDao.getById(ret.product.id)
                if (fresh != null && ret.qty > 0L) {
                    val restored = fresh.stockQty + ret.qty
                    productDao.incrementStock(fresh.id, ret.qty, now)
                    logs.add(
                        InventoryLog(
                            productId = fresh.id,
                            productName = fresh.name,
                            changeType = InventoryChangeType.RETURN.name,
                            deltaQty = ret.qty,
                            resultingQty = restored,
                            referenceNote = "Return on $invoiceNumber",
                            timestamp = now,
                        )
                    )
                }
            }
            if (logs.isNotEmpty()) {
                inventoryLogDao.insertAll(logs)
            }

            // Advance invoice sequence number
            profileDao.upsert(profile.copy(nextInvoiceSeq = seq + 1L, updatedAt = now))
            invoice
        }
        Result.success(createdInvoice)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun recordInvoicePayment(
        invoice: Invoice,
        paymentAmount: Double,
        paymentMethod: PaymentMethod,
    ): Result<Unit> = try {
        require(invoice.parsedStatus != InvoiceStatus.PAID) { "This invoice is already fully paid." }
        require(paymentAmount > 0.0) { "Payment amount must be greater than zero." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val fresh = invoiceDao.getById(invoice.id) ?: error("Invoice not found.")
            val applied = paymentAmount.coerceAtMost(fresh.balanceDue).roundMoney()
            val newPaid = (fresh.amountPaid + applied).coerceAtMost(fresh.grandTotal).roundMoney()
            val newDue = (fresh.grandTotal - newPaid).coerceAtLeast(0.0).roundMoney()
            val newStatus = if (newDue <= 0.009) InvoiceStatus.PAID else InvoiceStatus.PARTIAL
            invoiceDao.update(
                fresh.copy(
                    amountPaid = newPaid,
                    balanceDue = newDue,
                    status = newStatus.name,
                    paymentMethod = paymentMethod.name,
                    updatedAt = now,
                )
            )
            if (fresh.customerId.isNotBlank() && applied > 0.0) {
                customerDao.applyInvoiceDelta(
                    customerId = fresh.customerId,
                    addedSpend = 0.0,
                    dueDelta = -applied,
                    invoiceDelta = 0L,
                    updatedAt = now,
                )
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteInvoice(invoiceId: String): Result<Unit> = try {
        invoiceDao.deleteById(invoiceId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- Expenses & Staff CRUD ---

    suspend fun saveExpense(
        existingId: String?,
        title: String,
        category: ExpenseCategory,
        amount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
    ): Result<String> = try {
        val cleanTitle = title.trim()
        require(cleanTitle.length in 1..120) { "Expense title must be 1–120 characters." }
        require(amount > 0.0) { "Expense amount must be greater than zero." }
        val now = System.currentTimeMillis()
        val id = db.withTransaction {
            val existing = existingId?.takeIf { it.isNotBlank() }?.let { expenseDao.getById(it) }
            val record = Expense(
                id = existing?.id ?: UUID.randomUUID().toString(),
                title = cleanTitle,
                category = category.name,
                amount = amount.roundMoney(),
                paymentMethod = paymentMethod.name,
                dateMillis = existing?.dateMillis ?: now,
                notes = notes.trim().take(300),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
            expenseDao.upsert(record)
            record.id
        }
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> = try {
        expenseDao.deleteById(expenseId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveStaffMember(
        existingId: String?,
        name: String,
        role: String,
        phone: String,
        monthlySalary: Double,
        active: Boolean,
        notes: String,
    ): Result<String> = try {
        val cleanName = name.trim()
        require(cleanName.length in 1..120) { "Staff name must be 1–120 characters." }
        require(monthlySalary >= 0.0) { "Monthly salary cannot be negative." }
        val now = System.currentTimeMillis()
        val id = db.withTransaction {
            val existing = existingId?.takeIf { it.isNotBlank() }?.let { staffDao.getById(it) }
            val member = StaffMember(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = cleanName,
                role = role.trim().ifBlank { "Staff" }.take(60),
                phone = phone.trim().take(40),
                monthlySalary = monthlySalary.roundMoney(),
                advanceTaken = existing?.advanceTaken ?: 0.0,
                salaryPaid = existing?.salaryPaid ?: 0.0,
                totalPaid = existing?.totalPaid ?: 0.0,
                active = active,
                accessRole = existing?.accessRole ?: "CASHIER",
                pinHash = existing?.pinHash.orEmpty(),
                pinSalt = existing?.pinSalt.orEmpty(),
                joinedAt = existing?.joinedAt ?: now,
                notes = notes.trim().take(300),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
            staffDao.upsert(member)
            member.id
        }
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun recordSalaryPayment(
        staff: StaffMember,
        amount: Double,
        paymentMethod: PaymentMethod,
        paymentType: String,
        notes: String,
        logAsExpense: Boolean,
    ): Result<Unit> = try {
        require(amount > 0.0) { "Payment amount must be greater than zero." }
        val rounded = amount.roundMoney()
        val now = System.currentTimeMillis()
        val cleanType = paymentType.trim().ifBlank { "Salary" }.take(24)
        db.withTransaction {
            salaryPaymentDao.insert(
                SalaryPayment(
                    staffId = staff.id,
                    staffName = staff.name,
                    amount = rounded,
                    paymentMethod = paymentMethod.name,
                    paymentType = cleanType,
                    dateMillis = now,
                    notes = notes.trim().take(300),
                    createdAt = now,
                )
            )
            val salaryDelta = if (cleanType.equals("Salary", ignoreCase = true)) rounded else 0.0
            val advanceDelta = if (cleanType.equals("Advance", ignoreCase = true)) rounded else 0.0
            staffDao.addPayment(
                staffId = staff.id,
                salaryDelta = salaryDelta,
                advanceDelta = advanceDelta,
                totalDelta = rounded,
                updatedAt = now,
            )
            if (logAsExpense) {
                expenseDao.upsert(
                    Expense(
                        title = "$cleanType — ${staff.name}",
                        category = ExpenseCategory.SALARY.name,
                        amount = rounded,
                        paymentMethod = paymentMethod.name,
                        dateMillis = now,
                        notes = notes.trim().ifBlank { "Auto-logged from staff payroll" }.take(300),
                        createdAt = now,
                        updatedAt = now,
                    )
                )
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun startNewMonth(staff: StaffMember): Result<Double> = try {
        val now = System.currentTimeMillis()
        val carryForwardAdvance = db.withTransaction {
            val fresh = staffDao.getById(staff.id) ?: error("Staff member not found.")
            // Carry forward extra advance taken beyond monthly salary into the new month
            val carry = if (fresh.isOverpaid) kotlin.math.abs(fresh.balance).roundMoney() else 0.0
            staffDao.startNewMonth(
                staffId = fresh.id,
                carryForwardAdvance = carry,
                updatedAt = now,
            )
            carry
        }
        Result.success(carryForwardAdvance)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteStaffMember(staffId: String): Result<Unit> = try {
        db.withTransaction {
            salaryPaymentDao.deleteForStaff(staffId)
            staffDao.deleteById(staffId)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateStaffPinAndRole(
        staffId: String,
        accessRole: String,
        pinHash: String,
        pinSalt: String,
    ): Result<Unit> = try {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = staffDao.getById(staffId) ?: error("Staff member not found.")
            staffDao.upsert(
                existing.copy(
                    accessRole = accessRole,
                    pinHash = pinHash,
                    pinSalt = pinSalt,
                    updatedAt = now,
                )
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- Held / Parked Bills ---

    suspend fun saveHeldBill(bill: HeldBill): Result<String> = try {
        heldBillDao.upsert(bill.copy(updatedAt = System.currentTimeMillis()))
        Result.success(bill.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteHeldBill(billId: String): Result<Unit> = try {
        heldBillDao.deleteById(billId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- Suppliers & Purchase Orders ---

    suspend fun saveSupplier(
        existingId: String?,
        name: String,
        phone: String,
        email: String,
        address: String,
        taxId: String,
        payableBalance: Double,
        notes: String,
    ): Result<String> = try {
        val cleanName = name.trim()
        require(cleanName.length in 1..120) { "Supplier name must be 1–120 characters." }
        require(payableBalance >= 0.0) { "Payable balance cannot be negative." }
        val now = System.currentTimeMillis()
        val id = db.withTransaction {
            val existing = existingId?.takeIf { it.isNotBlank() }?.let { supplierDao.getById(it) }
            val record = Supplier(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = cleanName,
                phone = phone.trim().take(40),
                email = email.trim().take(120),
                address = address.trim().take(300),
                taxId = taxId.trim().take(64),
                payableBalance = payableBalance.roundMoney(),
                totalPurchased = existing?.totalPurchased ?: 0.0,
                notes = notes.trim().take(300),
                active = existing?.active ?: true,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
            supplierDao.upsert(record)
            record.id
        }
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteSupplier(supplierId: String): Result<Unit> = try {
        db.withTransaction {
            supplierPaymentDao.deleteForSupplier(supplierId)
            supplierDao.deleteById(supplierId)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun savePurchaseOrder(
        existingId: String?,
        supplier: Supplier,
        items: List<PurchaseOrderLineItem>,
        status: PurchaseOrderStatus,
        notes: String,
    ): Result<PurchaseOrder> = try {
        require(items.isNotEmpty()) { "Add at least one item to the purchase order." }
        val now = System.currentTimeMillis()
        val saved = db.withTransaction {
            val existing = existingId?.takeIf { it.isNotBlank() }?.let { purchaseOrderDao.getById(it) }
            val poNumber = if (existing != null) {
                existing.poNumber
            } else {
                val profile = profileDao.get() ?: BusinessProfile(createdAt = now, updatedAt = now)
                val seq = profile.nextPoSeq.coerceAtLeast(1L)
                profileDao.upsert(profile.copy(nextPoSeq = seq + 1L, updatedAt = now))
                formatPoNumber(seq)
            }
            val total = items.sumOf { it.lineTotal }.roundMoney()
            val order = PurchaseOrder(
                id = existing?.id ?: UUID.randomUUID().toString(),
                poNumber = poNumber,
                supplierId = supplier.id,
                supplierName = supplier.name,
                status = status.name,
                items = items,
                totalAmount = total,
                paidAmount = existing?.paidAmount ?: 0.0,
                notes = notes.trim().take(300),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
            purchaseOrderDao.upsert(order)
            order
        }
        Result.success(saved)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun receivePurchaseOrder(
        order: PurchaseOrder,
        receiveQuantities: Map<String, Long>,
        amountPaidNow: Double,
        paymentMethod: PaymentMethod,
        logAsExpense: Boolean,
    ): Result<PurchaseOrder> = try {
        val now = System.currentTimeMillis()
        val updatedOrder = db.withTransaction {
            val freshOrder = purchaseOrderDao.getById(order.id) ?: error("Purchase order not found.")
            var receivedValue = 0.0
            val logs = mutableListOf<InventoryLog>()
            val newItems = freshOrder.items.map { line ->
                val addQty = (receiveQuantities[line.productId] ?: 0L).coerceIn(0L, line.pendingQty)
                if (addQty > 0L) {
                    val freshProd = productDao.getById(line.productId)
                    if (freshProd != null) {
                        val resulting = freshProd.stockQty + addQty
                        productDao.incrementStock(freshProd.id, addQty, now)
                        if (line.unitCost > 0.0) {
                            productDao.updateCostPrice(freshProd.id, line.unitCost.roundMoney(), now)
                        }
                        logs.add(
                            InventoryLog(
                                productId = freshProd.id,
                                productName = freshProd.name,
                                changeType = InventoryChangeType.RESTOCK.name,
                                deltaQty = addQty,
                                resultingQty = resulting,
                                referenceNote = "PO ${freshOrder.poNumber}",
                                timestamp = now,
                            )
                        )
                    }
                    receivedValue += (addQty * line.unitCost)
                }
                line.copy(receivedQty = line.receivedQty + addQty)
            }
            if (logs.isNotEmpty()) {
                inventoryLogDao.insertAll(logs)
            }
            val roundedReceivedVal = receivedValue.roundMoney()
            val paidNow = amountPaidNow.coerceAtLeast(0.0).roundMoney()
            val allReceived = newItems.all { it.receivedQty >= it.orderedQty }
            val anyReceived = newItems.any { it.receivedQty > 0L }
            val nextStatus = when {
                allReceived -> PurchaseOrderStatus.RECEIVED
                anyReceived -> PurchaseOrderStatus.PARTIAL
                else -> freshOrder.parsedStatus
            }
            val newPaid = (freshOrder.paidAmount + paidNow).coerceAtMost(freshOrder.totalAmount).roundMoney()
            val updated = freshOrder.copy(
                items = newItems,
                status = nextStatus.name,
                paidAmount = newPaid,
                updatedAt = now,
            )
            purchaseOrderDao.upsert(updated)

            if (freshOrder.supplierId.isNotBlank() && (roundedReceivedVal > 0.0 || paidNow > 0.0)) {
                supplierDao.applyLedgerDelta(
                    supplierId = freshOrder.supplierId,
                    purchaseDelta = roundedReceivedVal,
                    payableDelta = (roundedReceivedVal - paidNow),
                    updatedAt = now,
                )
            }
            if (paidNow > 0.0) {
                supplierPaymentDao.insert(
                    SupplierPayment(
                        supplierId = freshOrder.supplierId,
                        supplierName = freshOrder.supplierName,
                        amount = paidNow,
                        paymentMethod = paymentMethod.name,
                        notes = "Paid on PO ${freshOrder.poNumber}",
                        dateMillis = now,
                        createdAt = now,
                    )
                )
                if (logAsExpense) {
                    expenseDao.upsert(
                        Expense(
                            title = "Supplier PO ${freshOrder.poNumber} — ${freshOrder.supplierName}",
                            category = ExpenseCategory.SUPPLIES.name,
                            amount = paidNow,
                            paymentMethod = paymentMethod.name,
                            dateMillis = now,
                            notes = "Auto-logged from received purchase order",
                            createdAt = now,
                            updatedAt = now,
                        )
                    )
                }
            }
            updated
        }
        Result.success(updatedOrder)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun recordSupplierPayment(
        supplier: Supplier,
        amount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        logAsExpense: Boolean,
    ): Result<Unit> = try {
        require(amount > 0.0) { "Payment amount must be greater than zero." }
        val rounded = amount.roundMoney()
        val now = System.currentTimeMillis()
        db.withTransaction {
            supplierPaymentDao.insert(
                SupplierPayment(
                    supplierId = supplier.id,
                    supplierName = supplier.name,
                    amount = rounded,
                    paymentMethod = paymentMethod.name,
                    notes = notes.trim().take(300),
                    dateMillis = now,
                    createdAt = now,
                )
            )
            supplierDao.applyLedgerDelta(
                supplierId = supplier.id,
                purchaseDelta = 0.0,
                payableDelta = -rounded,
                updatedAt = now,
            )
            if (logAsExpense) {
                expenseDao.upsert(
                    Expense(
                        title = "Paid Supplier — ${supplier.name}",
                        category = ExpenseCategory.SUPPLIES.name,
                        amount = rounded,
                        paymentMethod = paymentMethod.name,
                        dateMillis = now,
                        notes = notes.trim().ifBlank { "Supplier ledger payment" }.take(300),
                        createdAt = now,
                        updatedAt = now,
                    )
                )
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deletePurchaseOrder(poId: String): Result<Unit> = try {
        purchaseOrderDao.deleteById(poId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
