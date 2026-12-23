package com.example.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.model.BusinessProfile
import com.example.data.model.Customer
import com.example.data.model.PurchaseOrder
import com.example.data.model.formatMoney
import java.net.URLEncoder

/**
 * Zero-permission WhatsApp & share-sheet launcher for Udhaar payment reminders
 * and supplier purchase order summaries (complies with Google Play policies — no SMS/Contacts permissions).
 */
object WhatsAppHelper {

    fun sendUdhaarReminder(
        context: Context,
        customer: Customer,
        profile: BusinessProfile?,
    ) {
        val currency = profile?.currencySymbol?.ifBlank { "₹" } ?: "₹"
        val shopName = profile?.companyName?.ifBlank { "Our Store" } ?: "Our Store"
        val shopPhone = profile?.phone?.takeIf { it.isNotBlank() }?.let { "\nContact: $it" }.orEmpty()
        val dueText = formatMoney(customer.dueBalance, currency)

        val message = buildString {
            append("Namaste ${customer.name} ji,\n")
            append("This is a friendly payment reminder from *$shopName*.\n")
            append("Pending Balance (Udhaar): *$dueText*\n")
            append("Kindly clear the due via Cash or UPI at your convenience.")
            append(shopPhone)
            append("\nThank you!")
        }

        openWhatsAppOrShare(context, customer.phone, message, "Send Udhaar Reminder")
    }

    fun sharePurchaseOrder(
        context: Context,
        order: PurchaseOrder,
        supplierPhone: String,
        profile: BusinessProfile?,
    ) {
        val currency = profile?.currencySymbol?.ifBlank { "₹" } ?: "₹"
        val shopName = profile?.companyName?.ifBlank { "Our Store" } ?: "Our Store"
        val lines = order.items.joinToString("\n") { item ->
            val variant = listOfNotNull(
                item.size.takeIf { it.isNotBlank() },
                item.color.takeIf { it.isNotBlank() },
            ).joinToString("/")
            val variantSuffix = if (variant.isNotBlank()) " ($variant)" else ""
            "• ${item.name}$variantSuffix — Qty: ${item.orderedQty} @ ${formatMoney(item.unitCost, currency)}"
        }
        val message = buildString {
            append("Purchase Order: *${order.poNumber}*\n")
            append("From: *$shopName*\n")
            append("To: ${order.supplierName}\n")
            append("Date: ${order.formattedDate}\n\n")
            append("Items:\n$lines\n\n")
            append("Estimated Total: *${formatMoney(order.totalAmount, currency)}*")
            if (order.notes.isNotBlank()) append("\nNote: ${order.notes}")
        }
        openWhatsAppOrShare(context, supplierPhone, message, "Share Purchase Order")
    }

    private fun openWhatsAppOrShare(
        context: Context,
        rawPhone: String,
        message: String,
        chooserTitle: String,
    ) {
        val digits = rawPhone.filter { it.isDigit() }
        val waPhone = when {
            digits.length == 10 -> "91$digits"
            digits.length > 10 -> digits
            else -> ""
        }

        if (waPhone.isNotBlank()) {
            try {
                val encoded = URLEncoder.encode(message, "UTF-8")
                val uri = Uri.parse("https://api.whatsapp.com/send?phone=$waPhone&text=$encoded")
                val waIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(waIntent)
                return
            } catch (_: Exception) {
                // Fall back to system share sheet below
            }
        }

        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "No app available to share this message.", Toast.LENGTH_SHORT).show()
        }
    }
}
