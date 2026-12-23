package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.BusinessProfile
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.HeldBill
import com.example.data.model.InventoryLog
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.LoyaltyTransaction
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderLineItem
import com.example.data.model.SalaryPayment
import com.example.data.model.StaffMember
import com.example.data.model.Supplier
import com.example.data.model.SupplierPayment
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class InvoiceTypeConverters {
    @TypeConverter
    fun fromLineItems(items: List<InvoiceLineItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("productId", item.productId)
                put("name", item.name)
                put("sku", item.sku)
                put("unit", item.unit)
                put("size", item.size)
                put("color", item.color)
                put("qty", item.qty)
                put("unitPrice", item.unitPrice)
                put("taxRate", item.taxRate)
                put("lineSubtotal", item.lineSubtotal)
                put("lineTax", item.lineTax)
                put("lineTotal", item.lineTotal)
            }
            array.put(obj)
        }
        return array.toString()
    }

    @TypeConverter
    fun toLineItems(raw: String): List<InvoiceLineItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        InvoiceLineItem(
                            productId = obj.optString("productId", ""),
                            name = obj.optString("name", ""),
                            sku = obj.optString("sku", ""),
                            unit = obj.optString("unit", "pcs"),
                            size = obj.optString("size", ""),
                            color = obj.optString("color", ""),
                            qty = obj.optLong("qty", 1L),
                            unitPrice = obj.optDouble("unitPrice", 0.0),
                            taxRate = obj.optDouble("taxRate", 0.0),
                            lineSubtotal = obj.optDouble("lineSubtotal", 0.0),
                            lineTax = obj.optDouble("lineTax", 0.0),
                            lineTotal = obj.optDouble("lineTotal", 0.0),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun fromPoLineItems(items: List<PurchaseOrderLineItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("productId", item.productId)
                put("name", item.name)
                put("size", item.size)
                put("color", item.color)
                put("orderedQty", item.orderedQty)
                put("receivedQty", item.receivedQty)
                put("unitCost", item.unitCost)
            }
            array.put(obj)
        }
        return array.toString()
    }

    @TypeConverter
    fun toPoLineItems(raw: String): List<PurchaseOrderLineItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        PurchaseOrderLineItem(
                            productId = obj.optString("productId", ""),
                            name = obj.optString("name", ""),
                            size = obj.optString("size", ""),
                            color = obj.optString("color", ""),
                            orderedQty = obj.optLong("orderedQty", 1L),
                            receivedQty = obj.optLong("receivedQty", 0L),
                            unitCost = obj.optDouble("unitCost", 0.0),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY LOWER(name) ASC")
    fun observeAll(): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE stockQty <= lowStockThreshold ORDER BY stockQty ASC")
    fun observeLowStock(): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): Product?

    @Query("SELECT * FROM products WHERE TRIM(barcode) = TRIM(:barcode) AND TRIM(barcode) != '' LIMIT 1")
    suspend fun getByBarcode(barcode: String): Product?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(product: Product)

    @Update
    suspend fun update(product: Product)

    @Query("UPDATE products SET stockQty = :newQty, updatedAt = :updatedAt WHERE id = :productId")
    suspend fun updateStock(productId: String, newQty: Long, updatedAt: Long)

    @Query("UPDATE products SET costPrice = :costPrice, updatedAt = :updatedAt WHERE id = :productId")
    suspend fun updateCostPrice(productId: String, costPrice: Double, updatedAt: Long)

    @Query("UPDATE products SET stockQty = MAX(0, stockQty - :qtySold), updatedAt = :updatedAt WHERE id = :productId")
    suspend fun decrementStock(productId: String, qtySold: Long, updatedAt: Long)

    @Query("UPDATE products SET stockQty = stockQty + :qtyReturned, updatedAt = :updatedAt WHERE id = :productId")
    suspend fun incrementStock(productId: String, qtyReturned: Long, updatedAt: Long)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface InventoryLogDao {
    @Query("SELECT * FROM inventory_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeRecent(): Flow<List<InventoryLog>>

    @Query("SELECT * FROM inventory_logs WHERE productId = :productId ORDER BY timestamp DESC")
    fun observeForProduct(productId: String): Flow<List<InventoryLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: InventoryLog)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<InventoryLog>)

    @Query("DELETE FROM inventory_logs WHERE productId = :productId")
    suspend fun deleteForProduct(productId: String)
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY LOWER(name) ASC")
    fun observeAll(): Flow<List<Customer>>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): Customer?

    @Query("SELECT * FROM customers WHERE TRIM(phone) = TRIM(:phone) LIMIT 1")
    suspend fun getByPhone(phone: String): Customer?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(customer: Customer)

    @Update
    suspend fun update(customer: Customer)

    @Query("UPDATE customers SET dueBalance = :newDue, updatedAt = :updatedAt WHERE id = :customerId")
    suspend fun updateDueBalance(customerId: String, newDue: Double, updatedAt: Long)

    @Query(
        """
        UPDATE customers
        SET totalSpent = totalSpent + :addedSpend,
            dueBalance = MAX(0, dueBalance + :dueDelta),
            invoiceCount = invoiceCount + :invoiceDelta,
            updatedAt = :updatedAt
        WHERE id = :customerId
        """
    )
    suspend fun applyInvoiceDelta(
        customerId: String,
        addedSpend: Double,
        dueDelta: Double,
        invoiceDelta: Long,
        updatedAt: Long,
    )

    @Query(
        """
        UPDATE customers
        SET loyaltyPoints = MAX(0, loyaltyPoints + :pointsDelta),
            lifetimePointsEarned = lifetimePointsEarned + :earnedDelta,
            updatedAt = :updatedAt
        WHERE id = :customerId
        """
    )
    suspend fun applyLoyaltyDelta(
        customerId: String,
        pointsDelta: Long,
        earnedDelta: Long,
        updatedAt: Long,
    )

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface InvoiceDao {
    @Query("SELECT * FROM invoices ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<Invoice>>

    @Query("SELECT * FROM invoices WHERE customerId = :customerId ORDER BY createdAt DESC")
    fun observeByCustomer(customerId: String): Flow<List<Invoice>>

    @Query("SELECT * FROM invoices WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): Invoice?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(invoice: Invoice)

    @Update
    suspend fun update(invoice: Invoice)

    @Delete
    suspend fun delete(invoice: Invoice)

    @Query("DELETE FROM invoices WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface BusinessProfileDao {
    @Query("SELECT * FROM business_profile WHERE id = :id LIMIT 1")
    fun observe(id: String = BusinessProfile.PROFILE_ID): Flow<BusinessProfile?>

    @Query("SELECT * FROM business_profile WHERE id = :id LIMIT 1")
    suspend fun get(id: String = BusinessProfile.PROFILE_ID): BusinessProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: BusinessProfile)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY dateMillis DESC, createdAt DESC")
    fun observeAll(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): Expense?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(expense: Expense)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface StaffMemberDao {
    @Query("SELECT * FROM staff_members ORDER BY active DESC, LOWER(name) ASC")
    fun observeAll(): Flow<List<StaffMember>>

    @Query("SELECT * FROM staff_members WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): StaffMember?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(staff: StaffMember)

    @Query(
        """
        UPDATE staff_members
        SET salaryPaid = salaryPaid + :salaryDelta,
            advanceTaken = advanceTaken + :advanceDelta,
            totalPaid = totalPaid + :totalDelta,
            updatedAt = :updatedAt
        WHERE id = :staffId
        """
    )
    suspend fun addPayment(
        staffId: String,
        salaryDelta: Double,
        advanceDelta: Double,
        totalDelta: Double,
        updatedAt: Long,
    )

    @Query(
        """
        UPDATE staff_members
        SET advanceTaken = :carryForwardAdvance,
            salaryPaid = 0.0,
            updatedAt = :updatedAt
        WHERE id = :staffId
        """
    )
    suspend fun startNewMonth(
        staffId: String,
        carryForwardAdvance: Double,
        updatedAt: Long,
    )

    @Query("DELETE FROM staff_members WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SalaryPaymentDao {
    @Query("SELECT * FROM salary_payments ORDER BY dateMillis DESC, createdAt DESC")
    fun observeAll(): Flow<List<SalaryPayment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: SalaryPayment)

    @Query("DELETE FROM salary_payments WHERE staffId = :staffId")
    suspend fun deleteForStaff(staffId: String)
}

@Dao
interface HeldBillDao {
    @Query("SELECT * FROM held_bills ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<HeldBill>>

    @Query("SELECT * FROM held_bills WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): HeldBill?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bill: HeldBill)

    @Query("DELETE FROM held_bills WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface LoyaltyTransactionDao {
    @Query("SELECT * FROM loyalty_transactions WHERE customerId = :customerId ORDER BY timestamp DESC")
    fun observeForCustomer(customerId: String): Flow<List<LoyaltyTransaction>>

    @Query("SELECT * FROM loyalty_transactions ORDER BY timestamp DESC LIMIT 200")
    fun observeRecent(): Flow<List<LoyaltyTransaction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: LoyaltyTransaction)

    @Query("DELETE FROM loyalty_transactions WHERE customerId = :customerId")
    suspend fun deleteForCustomer(customerId: String)
}

@Dao
interface SupplierDao {
    @Query("SELECT * FROM suppliers ORDER BY active DESC, LOWER(name) ASC")
    fun observeAll(): Flow<List<Supplier>>

    @Query("SELECT * FROM suppliers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): Supplier?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(supplier: Supplier)

    @Query(
        """
        UPDATE suppliers
        SET totalPurchased = totalPurchased + :purchaseDelta,
            payableBalance = MAX(0, payableBalance + :payableDelta),
            updatedAt = :updatedAt
        WHERE id = :supplierId
        """
    )
    suspend fun applyLedgerDelta(
        supplierId: String,
        purchaseDelta: Double,
        payableDelta: Double,
        updatedAt: Long,
    )

    @Query("DELETE FROM suppliers WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface PurchaseOrderDao {
    @Query("SELECT * FROM purchase_orders ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PurchaseOrder>>

    @Query("SELECT * FROM purchase_orders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PurchaseOrder?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(order: PurchaseOrder)

    @Query("DELETE FROM purchase_orders WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SupplierPaymentDao {
    @Query("SELECT * FROM supplier_payments ORDER BY dateMillis DESC, createdAt DESC")
    fun observeAll(): Flow<List<SupplierPayment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: SupplierPayment)

    @Query("DELETE FROM supplier_payments WHERE supplierId = :supplierId")
    suspend fun deleteForSupplier(supplierId: String)
}

@Database(
    entities = [
        Product::class,
        InventoryLog::class,
        Customer::class,
        Invoice::class,
        BusinessProfile::class,
        Expense::class,
        StaffMember::class,
        SalaryPayment::class,
        HeldBill::class,
        LoyaltyTransaction::class,
        Supplier::class,
        PurchaseOrder::class,
        SupplierPayment::class,
    ],
    version = 8,
    exportSchema = false,
)
@TypeConverters(InvoiceTypeConverters::class)
abstract class BillStockDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun inventoryLogDao(): InventoryLogDao
    abstract fun customerDao(): CustomerDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun businessProfileDao(): BusinessProfileDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun staffMemberDao(): StaffMemberDao
    abstract fun salaryPaymentDao(): SalaryPaymentDao
    abstract fun heldBillDao(): HeldBillDao
    abstract fun loyaltyTransactionDao(): LoyaltyTransactionDao
    abstract fun supplierDao(): SupplierDao
    abstract fun purchaseOrderDao(): PurchaseOrderDao
    abstract fun supplierPaymentDao(): SupplierPaymentDao

    companion object {
        @Volatile
        private var INSTANCE: BillStockDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expenses` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `staff_members` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `name` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `monthlySalary` REAL NOT NULL,
                        `totalPaid` REAL NOT NULL,
                        `active` INTEGER NOT NULL,
                        `joinedAt` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `salary_payments` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `staffId` TEXT NOT NULL,
                        `staffName` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `paymentType` TEXT NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `staff_members` ADD COLUMN `advanceTaken` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `staff_members` ADD COLUMN `salaryPaid` REAL NOT NULL DEFAULT 0.0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `returnedItems` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `returnAmount` REAL NOT NULL DEFAULT 0.0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `size` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `color` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `imagePath` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `cashPaid` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `upiPaid` REAL NOT NULL DEFAULT 0.0")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `loyaltyPoints` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `lifetimePointsEarned` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `redeemedPoints` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `loyaltyDiscount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `pointsEarned` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `business_profile` ADD COLUMN `nextPoSeq` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `staff_members` ADD COLUMN `accessRole` TEXT NOT NULL DEFAULT 'CASHIER'")
                db.execSQL("ALTER TABLE `staff_members` ADD COLUMN `pinHash` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `staff_members` ADD COLUMN `pinSalt` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `held_bills` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `label` TEXT NOT NULL,
                        `items` TEXT NOT NULL,
                        `returnedItems` TEXT NOT NULL,
                        `customerId` TEXT NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `walkInName` TEXT NOT NULL,
                        `walkInPhone` TEXT NOT NULL,
                        `discountType` TEXT NOT NULL,
                        `discountValueText` TEXT NOT NULL,
                        `redeemedPoints` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `itemCount` INTEGER NOT NULL,
                        `estimatedTotal` REAL NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loyalty_transactions` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `customerId` TEXT NOT NULL,
                        `invoiceId` TEXT NOT NULL,
                        `invoiceNumber` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `pointsDelta` INTEGER NOT NULL,
                        `balanceAfter` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `suppliers` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `taxId` TEXT NOT NULL,
                        `payableBalance` REAL NOT NULL,
                        `totalPurchased` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `active` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `purchase_orders` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `poNumber` TEXT NOT NULL,
                        `supplierId` TEXT NOT NULL,
                        `supplierName` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `items` TEXT NOT NULL,
                        `totalAmount` REAL NOT NULL,
                        `paidAmount` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `supplier_payments` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `supplierId` TEXT NOT NULL,
                        `supplierName` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): BillStockDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BillStockDatabase::class.java,
                    "billstock_local.db",
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                    )
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
