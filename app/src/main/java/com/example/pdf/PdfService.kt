package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.local.ShopPreferences
import com.example.data.model.BusinessProfile
import com.example.data.model.DiscountType
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.data.model.formatMoney
import com.example.ui.reports.ReportSummary
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates print-ready A4 PDF invoices (595 x 842 pt) with company branding,
 * customer billing card, multi-page itemized product table, tax & discount breakdown,
 * payment status stamp, and secure FileProvider sharing / export helpers.
 */
object PdfService {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_LEFT = 36f
    private const val MARGIN_RIGHT = 559f
    private const val CONTENT_WIDTH = MARGIN_RIGHT - MARGIN_LEFT

    // Cohesive BillStock emerald & slate print palette
    private val BRAND_DARK = Color.rgb(7, 59, 44)       // #073B2C
    private val BRAND_EMERALD = Color.rgb(11, 110, 79)  // #0B6E4F
    private val BRAND_TINT = Color.rgb(233, 246, 240)   // #E9F6F0
    private val INK_PRIMARY = Color.rgb(20, 29, 26)     // #141D1A
    private val INK_SECONDARY = Color.rgb(77, 94, 88)   // #4D5E58
    private val BORDER_LIGHT = Color.rgb(214, 224, 219) // #D6E0DB
    private val ROW_ALT = Color.rgb(246, 249, 248)      // #F6F9F8
    private val STATUS_PAID_BG = Color.rgb(209, 242, 229)
    private val STATUS_PAID_FG = Color.rgb(6, 78, 52)
    private val STATUS_WARN_BG = Color.rgb(254, 235, 200)
    private val STATUS_WARN_FG = Color.rgb(146, 64, 14)
    private val STATUS_DUE_BG = Color.rgb(254, 226, 226)
    private val STATUS_DUE_FG = Color.rgb(153, 27, 27)

    suspend fun generateInvoicePdf(
        context: Context,
        invoice: Invoice,
        profile: BusinessProfile?,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val currency = profile?.currencySymbol?.ifBlank { "$" } ?: "$"
            val companyName = profile?.companyName?.ifBlank { "My Retail Store" } ?: "My Retail Store"
            val doc = PdfDocument()

            // Pre-paginate items so totals + signatory always have clean breathing room above footer
            val items = invoice.items
            val firstPageSingleCap = 6
            val firstPageMultiCap = 10
            val nextPageLastCap = 11
            val nextPageMidCap = 15
            val pagesItems = mutableListOf<List<Int>>()
            when {
                items.isEmpty() -> pagesItems.add(emptyList())
                items.size <= firstPageSingleCap -> pagesItems.add(items.indices.toList())
                else -> {
                    var idx = minOf(items.size, firstPageMultiCap)
                    pagesItems.add((0 until idx).toList())
                    while (idx < items.size) {
                        val remaining = items.size - idx
                        val take = if (remaining <= nextPageLastCap) remaining else nextPageMidCap
                        val end = minOf(items.size, idx + take)
                        pagesItems.add((idx until end).toList())
                        idx = end
                    }
                    // If the last page exceeds nextPageLastCap (e.g. exact mid page), append a clean totals page
                    if (pagesItems.last().size > nextPageLastCap) {
                        pagesItems.add(emptyList())
                    }
                }
            }

            val totalPages = pagesItems.size
            for (pageIndex in pagesItems.indices) {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                val isFirstPage = pageIndex == 0
                val isLastPage = pageIndex == totalPages - 1

                var y = if (isFirstPage) {
                    drawFirstPageHeader(canvas, invoice, profile, companyName)
                } else {
                    drawContinuationHeader(canvas, invoice, companyName)
                }

                val indices = pagesItems[pageIndex]
                if (indices.isNotEmpty()) {
                    y = drawItemsTableHeader(canvas, y)
                    indices.forEachIndexed { localIdx, globalIdx ->
                        val item = items[globalIdx]
                        y = drawItemRow(canvas, y, globalIdx + 1, item, currency, shaded = localIdx % 2 == 1)
                    }

                    // Bottom table border line
                    val linePaint = Paint().apply {
                        color = BORDER_LIGHT
                        strokeWidth = 1f
                    }
                    canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, linePaint)
                    y += 18f
                }

                if (isLastPage) {
                    drawTotalsAndNotes(canvas, y, invoice, profile, currency)
                } else {
                    val contPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = INK_SECONDARY
                        textSize = 9.5f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                        textAlign = Paint.Align.RIGHT
                    }
                    canvas.drawText("Continued on next page...", MARGIN_RIGHT, y + 6f, contPaint)
                }

                drawFooter(canvas, invoice.invoiceNumber, pageIndex + 1, totalPages, profile)
                doc.finishPage(page)
            }

            val invoicesDir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val safeName = invoice.invoiceNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val outputFile = File(invoicesDir, "$safeName.pdf")
            FileOutputStream(outputFile).use { stream ->
                doc.writeTo(stream)
            }
            doc.close()
            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawFirstPageHeader(
        canvas: Canvas,
        invoice: Invoice,
        profile: BusinessProfile?,
        companyName: String,
    ): Float {
        // Top branded emerald banner
        val bannerPaint = Paint().apply { color = BRAND_DARK }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 118f, bannerPaint)

        // Subtle emerald accent bar along banner bottom
        val accentPaint = Paint().apply { color = BRAND_EMERALD }
        canvas.drawRect(0f, 112f, PAGE_WIDTH.toFloat(), 118f, accentPaint)

        // Company Name
        val companyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(truncateText(companyName, companyPaint, 330f), MARGIN_LEFT, 44f, companyPaint)

        // Company Contact Details
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(210, 232, 223)
            textSize = 9.5f
        }
        var compY = 62f
        val owner = profile?.ownerName?.trim().orEmpty()
        val address = profile?.address?.trim().orEmpty()
        val contactLine = listOfNotNull(
            profile?.phone?.trim()?.takeIf { it.isNotEmpty() }?.let { "Ph: $it" },
            profile?.email?.trim()?.takeIf { it.isNotEmpty() },
        ).joinToString("  |  ")
        val taxId = profile?.taxId?.trim().orEmpty()

        if (address.isNotEmpty()) {
            canvas.drawText(truncateText(address, subPaint, 330f), MARGIN_LEFT, compY, subPaint)
            compY += 13f
        } else if (owner.isNotEmpty()) {
            canvas.drawText(truncateText("Proprietor: $owner", subPaint, 330f), MARGIN_LEFT, compY, subPaint)
            compY += 13f
        }
        if (contactLine.isNotEmpty()) {
            canvas.drawText(truncateText(contactLine, subPaint, 330f), MARGIN_LEFT, compY, subPaint)
            compY += 13f
        }
        if (taxId.isNotEmpty()) {
            canvas.drawText(truncateText("Tax / GST ID: $taxId", subPaint, 330f), MARGIN_LEFT, compY, subPaint)
        }

        // Right-side "TAX INVOICE" title + Invoice Number
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(244, 201, 93) // warm gold highlight
            textSize = 11f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("TAX INVOICE", MARGIN_RIGHT, 38f, titlePaint)

        val invNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(invoice.invoiceNumber, MARGIN_RIGHT, 59f, invNumPaint)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(210, 232, 223)
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Date: ${invoice.formattedShortDate}", MARGIN_RIGHT, 76f, datePaint)

        // Status pill inside header
        val status = invoice.parsedStatus
        val (badgeBg, badgeFg) = when (status) {
            InvoiceStatus.PAID -> STATUS_PAID_BG to STATUS_PAID_FG
            InvoiceStatus.PARTIAL -> STATUS_WARN_BG to STATUS_WARN_FG
            InvoiceStatus.DUE -> STATUS_DUE_BG to STATUS_DUE_FG
        }
        val badgeText = status.label.uppercase()
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = badgeFg
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val badgeWidth = maxOf(56f, badgePaint.measureText(badgeText) + 20f)
        val badgeRect = RectF(MARGIN_RIGHT - badgeWidth, 84f, MARGIN_RIGHT, 102f)
        canvas.drawRoundRect(badgeRect, 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeBg })
        canvas.drawText(badgeText, badgeRect.centerX(), badgeRect.centerY() + 3f, badgePaint)

        // Bill To + Payment Summary side-by-side cards
        val cardTop = 136f
        val cardHeight = 94f
        val gap = 14f
        val leftCardW = 305f
        val rightCardLeft = MARGIN_LEFT + leftCardW + gap

        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ROW_ALT }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER_LIGHT
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val billToRect = RectF(MARGIN_LEFT, cardTop, MARGIN_LEFT + leftCardW, cardTop + cardHeight)
        val metaRect = RectF(rightCardLeft, cardTop, MARGIN_RIGHT, cardTop + cardHeight)
        canvas.drawRoundRect(billToRect, 8f, 8f, cardBgPaint)
        canvas.drawRoundRect(billToRect, 8f, 8f, cardBorderPaint)
        canvas.drawRoundRect(metaRect, 8f, 8f, cardBgPaint)
        canvas.drawRoundRect(metaRect, 8f, 8f, cardBorderPaint)

        val sectionLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BRAND_EMERALD
            textSize = 8.5f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_PRIMARY
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_SECONDARY
            textSize = 9.2f
        }

        // Left: Bill To
        canvas.drawText("BILL TO", MARGIN_LEFT + 12f, cardTop + 18f, sectionLabelPaint)
        canvas.drawText(
            truncateText(invoice.customerName, namePaint, leftCardW - 24f),
            MARGIN_LEFT + 12f,
            cardTop + 36f,
            namePaint,
        )
        var cy = cardTop + 51f
        if (invoice.customerPhone.isNotBlank()) {
            canvas.drawText(
                truncateText("Phone: ${invoice.customerPhone}", infoPaint, leftCardW - 24f),
                MARGIN_LEFT + 12f,
                cy,
                infoPaint,
            )
            cy += 13f
        }
        if (invoice.customerEmail.isNotBlank()) {
            canvas.drawText(
                truncateText("Email: ${invoice.customerEmail}", infoPaint, leftCardW - 24f),
                MARGIN_LEFT + 12f,
                cy,
                infoPaint,
            )
            cy += 13f
        }
        if (invoice.customerAddress.isNotBlank()) {
            canvas.drawText(
                truncateText(invoice.customerAddress, infoPaint, leftCardW - 24f),
                MARGIN_LEFT + 12f,
                cy,
                infoPaint,
            )
            cy += 13f
        }
        if (invoice.customerTaxId.isNotBlank() && cy <= cardTop + cardHeight - 6f) {
            canvas.drawText(
                truncateText("Tax ID: ${invoice.customerTaxId}", infoPaint, leftCardW - 24f),
                MARGIN_LEFT + 12f,
                cy,
                infoPaint,
            )
        }

        // Right: Invoice Details
        val valueRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_PRIMARY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("PAYMENT DETAILS", rightCardLeft + 12f, cardTop + 18f, sectionLabelPaint)
        var my = cardTop + 36f
        val rows = listOf(
            "Payment Mode" to invoice.parsedPaymentMethod.label,
            "Items Count" to invoice.items.sumOf { it.qty }.toString(),
            "Issued Time" to invoice.formattedDate.substringAfter(", ", invoice.formattedShortDate),
            "Status" to invoice.parsedStatus.label,
        )
        rows.forEach { (label, value) ->
            canvas.drawText(label, rightCardLeft + 12f, my, infoPaint)
            canvas.drawText(value, MARGIN_RIGHT - 12f, my, valueRightPaint)
            my += 15f
        }

        return cardTop + cardHeight + 22f
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        invoice: Invoice,
        companyName: String,
    ): Float {
        val barPaint = Paint().apply { color = BRAND_DARK }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, barPaint)
        val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(210, 232, 223)
            textSize = 10f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(truncateText(companyName, leftPaint, 300f), MARGIN_LEFT, 27f, leftPaint)
        canvas.drawText("${invoice.invoiceNumber} (Continued)", MARGIN_RIGHT, 27f, rightPaint)
        return 66f
    }

    private fun drawItemsTableHeader(canvas: Canvas, topY: Float): Float {
        val headerH = 26f
        val rect = RectF(MARGIN_LEFT, topY, MARGIN_RIGHT, topY + headerH)
        canvas.drawRoundRect(rect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_EMERALD })

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightPaint = Paint(labelPaint).apply { textAlign = Paint.Align.RIGHT }
        val centerPaint = Paint(labelPaint).apply { textAlign = Paint.Align.CENTER }

        val textY = topY + 16.5f
        canvas.drawText("#", MARGIN_LEFT + 10f, textY, labelPaint)
        canvas.drawText("ITEM / DESCRIPTION", MARGIN_LEFT + 34f, textY, labelPaint)
        canvas.drawText("QTY", 332f, textY, centerPaint)
        canvas.drawText("RATE", 408f, textY, rightPaint)
        canvas.drawText("TAX", 464f, textY, rightPaint)
        canvas.drawText("AMOUNT", MARGIN_RIGHT - 10f, textY, rightPaint)
        return topY + headerH
    }

    private fun drawItemRow(
        canvas: Canvas,
        topY: Float,
        index: Int,
        item: com.example.data.model.InvoiceLineItem,
        currency: String,
        shaded: Boolean,
    ): Float {
        val sizeColorText = item.formattedSizeColor
        val hasSizeColor = sizeColorText.isNotBlank()
        val hasSku = item.sku.isNotBlank()
        val rowH = 26f + (if (hasSizeColor) 11f else 0f) + (if (hasSku) 10f else 0f)
        if (shaded) {
            canvas.drawRect(MARGIN_LEFT, topY, MARGIN_RIGHT, topY + rowH, Paint().apply { color = ROW_ALT })
        }

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_SECONDARY
            textSize = 9f
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_PRIMARY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sizeColorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(66, 66, 66)
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val skuPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_SECONDARY
            textSize = 7.6f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_PRIMARY
            textSize = 9.2f
            textAlign = Paint.Align.CENTER
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_PRIMARY
            textSize = 9.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        val amountPaint = Paint(rightPaint).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val baseLineY = topY + 15f
        canvas.drawText(index.toString(), MARGIN_LEFT + 10f, baseLineY, numPaint)
        canvas.drawText(truncateText(item.name, namePaint, 252f), MARGIN_LEFT + 34f, baseLineY, namePaint)
        var subY = baseLineY + 10.5f
        if (hasSizeColor) {
            canvas.drawText(truncateText(sizeColorText, sizeColorPaint, 252f), MARGIN_LEFT + 34f, subY, sizeColorPaint)
            subY += 10f
        }
        if (hasSku) {
            canvas.drawText(truncateText("SKU: ${item.sku}", skuPaint, 252f), MARGIN_LEFT + 34f, subY, skuPaint)
        }
        canvas.drawText("${item.qty} ${item.unit}", 332f, baseLineY, centerPaint)
        canvas.drawText(formatMoney(item.unitPrice, currency), 408f, baseLineY, rightPaint)
        canvas.drawText(
            if (item.taxRate > 0.0) "${trimZero(item.taxRate)}%" else "0%",
            464f,
            baseLineY,
            rightPaint,
        )
        canvas.drawText(formatMoney(item.lineTotal, currency), MARGIN_RIGHT - 10f, baseLineY, amountPaint)

        return topY + rowH
    }

    private fun drawTotalsAndNotes(
        canvas: Canvas,
        startY: Float,
        invoice: Invoice,
        profile: BusinessProfile?,
        currency: String,
    ) {
        val leftMaxW = 265f
        val totalsLeft = 330f
        var ty = startY

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_SECONDARY
            textSize = 9.5f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_PRIMARY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }

        // Left: Notes & Terms
        val sectionHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BRAND_EMERALD
            textSize = 8.5f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val notesText = invoice.notes.ifBlank { profile?.footerNote.orEmpty() }
        if (notesText.isNotBlank()) {
            canvas.drawText("NOTES & TERMS", MARGIN_LEFT, ty + 10f, sectionHeader)
            val lines = wrapText(notesText, labelPaint, leftMaxW).take(5)
            var ny = ty + 25f
            lines.forEach { line ->
                canvas.drawText(line, MARGIN_LEFT, ny, labelPaint)
                ny += 13f
            }
        }

        // Right: Summary Box
        canvas.drawText("Subtotal", totalsLeft, ty + 10f, labelPaint)
        canvas.drawText(formatMoney(invoice.subtotal, currency), MARGIN_RIGHT - 6f, ty + 10f, valPaint)
        ty += 22f

        if (invoice.discountAmount > 0.0) {
            val discLabel = if (invoice.parsedDiscountType == DiscountType.PERCENT) {
                "Discount (${trimZero(invoice.discountValue)}%)"
            } else {
                "Discount"
            }
            canvas.drawText(discLabel, totalsLeft, ty, labelPaint)
            canvas.drawText("-${formatMoney(invoice.discountAmount, currency)}", MARGIN_RIGHT - 6f, ty, valPaint)
            ty += 18f
        }

        canvas.drawText("Tax / GST", totalsLeft, ty, labelPaint)
        canvas.drawText(formatMoney(invoice.taxAmount, currency), MARGIN_RIGHT - 6f, ty, valPaint)
        ty += 16f

        if (invoice.returnAmount > 0.009) {
            val retPaint = Paint(labelPaint).apply { color = STATUS_DUE_FG }
            val retValPaint = Paint(valPaint).apply { color = STATUS_DUE_FG }
            canvas.drawText("Return Credit", totalsLeft, ty, retPaint)
            canvas.drawText("-${formatMoney(invoice.returnAmount, currency)}", MARGIN_RIGHT - 6f, ty, retValPaint)
            ty += 16f
        }

        if (invoice.loyaltyDiscount > 0.009) {
            val loyPaint = Paint(labelPaint).apply { color = BRAND_EMERALD }
            val loyValPaint = Paint(valPaint).apply { color = BRAND_EMERALD }
            val ptsLabel = if (invoice.redeemedPoints > 0L) " (${invoice.redeemedPoints} pts)" else ""
            canvas.drawText("Loyalty Redeemed$ptsLabel", totalsLeft, ty, loyPaint)
            canvas.drawText("-${formatMoney(invoice.loyaltyDiscount, currency)}", MARGIN_RIGHT - 6f, ty, loyValPaint)
            ty += 16f
        }

        // Highlighted Grand Total Pill
        val gtRect = RectF(totalsLeft - 10f, ty, MARGIN_RIGHT, ty + 32f)
        canvas.drawRoundRect(gtRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_TINT })
        val gtLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BRAND_DARK
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val gtValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BRAND_DARK
            textSize = 12.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("GRAND TOTAL", totalsLeft, ty + 20f, gtLabelPaint)
        canvas.drawText(formatMoney(invoice.grandTotal, currency), MARGIN_RIGHT - 8f, ty + 20.5f, gtValPaint)
        ty += 48f

        val cashPaid = invoice.resolvedCashPaid
        val upiPaid = invoice.resolvedUpiPaid
        if (cashPaid > 0.009) {
            canvas.drawText("Cash Paid", totalsLeft, ty, labelPaint)
            canvas.drawText(formatMoney(cashPaid, currency), MARGIN_RIGHT - 6f, ty, valPaint)
            ty += 16f
        }
        if (upiPaid > 0.009) {
            canvas.drawText("UPI Paid", totalsLeft, ty, labelPaint)
            canvas.drawText(formatMoney(upiPaid, currency), MARGIN_RIGHT - 6f, ty, valPaint)
            ty += 16f
        }
        if (cashPaid <= 0.009 && upiPaid <= 0.009 && invoice.amountPaid > 0.009) {
            canvas.drawText("Amount Paid", totalsLeft, ty, labelPaint)
            canvas.drawText(formatMoney(invoice.amountPaid, currency), MARGIN_RIGHT - 6f, ty, valPaint)
            ty += 16f
        }

        val duePaint = Paint(valPaint).apply {
            color = if (invoice.balanceDue > 0.009) STATUS_DUE_FG else STATUS_PAID_FG
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(if (invoice.balanceDue > 0.009) "Balance / Udhaar" else "Balance Due", totalsLeft, ty, labelPaint)
        canvas.drawText(formatMoney(invoice.balanceDue, currency), MARGIN_RIGHT - 6f, ty, duePaint)
        if (invoice.pointsEarned > 0L) {
            ty += 16f
            val earnedPaint = Paint(labelPaint).apply { color = BRAND_EMERALD }
            val earnedValPaint = Paint(valPaint).apply {
                color = BRAND_EMERALD
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText("Loyalty Points Earned", totalsLeft, ty, earnedPaint)
            canvas.drawText("+${invoice.pointsEarned} pts", MARGIN_RIGHT - 6f, ty, earnedValPaint)
        }

        // Authorized signatory block anchored neatly above footer
        val sigY = minOf(maxOf(ty + 66f, 705f), 748f)
        val sigLine = Paint().apply {
            color = BORDER_LIGHT
            strokeWidth = 1f
        }
        canvas.drawLine(MARGIN_RIGHT - 160f, sigY, MARGIN_RIGHT, sigY, sigLine)
        val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_SECONDARY
            textSize = 8.5f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Authorized Signatory", MARGIN_RIGHT - 80f, sigY + 13f, sigPaint)
        val storeName = profile?.companyName?.ifBlank { "BillStock Store" } ?: "BillStock Store"
        canvas.drawText("For ${truncateText(storeName, sigPaint, 150f)}", MARGIN_RIGHT - 80f, sigY - 6f, sigPaint)
    }

    private fun drawFooter(
        canvas: Canvas,
        invoiceNumber: String,
        pageNumber: Int,
        totalPages: Int,
        profile: BusinessProfile?,
    ) {
        val lineY = PAGE_HEIGHT - 44f
        canvas.drawLine(MARGIN_LEFT, lineY, MARGIN_RIGHT, lineY, Paint().apply {
            color = BORDER_LIGHT
            strokeWidth = 0.8f
        })
        val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_SECONDARY
            textSize = 8.2f
        }
        val rightPaint = Paint(leftPaint).apply { textAlign = Paint.Align.RIGHT }
        val note = profile?.companyName?.takeIf { it.isNotBlank() }?.let { "$it  •  Computer-generated invoice" }
            ?: "Computer-generated invoice"
        canvas.drawText(truncateText(note, leftPaint, 340f), MARGIN_LEFT, lineY + 16f, leftPaint)
        canvas.drawText("$invoiceNumber  |  Page $pageNumber of $totalPages", MARGIN_RIGHT, lineY + 16f, rightPaint)
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 3 && paint.measureText(text.substring(0, end) + "...") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "..."
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.replace("\n", " \n ").split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (word == "\n") {
                lines.add(current.toString().trim())
                current = StringBuilder()
                continue
            }
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString().trim())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString().trim())
        return lines
    }

    private fun trimZero(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.2f", value)

    // --- Sharing & Viewing Helpers (Zero Storage Permissions Required) ---

    fun getPdfUri(context: Context, pdfFile: File): Uri =
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )

    fun shareInvoicePdf(context: Context, pdfFile: File, invoiceNumber: String) {
        val uri = getPdfUri(context, pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Invoice $invoiceNumber")
            putExtra(Intent.EXTRA_TEXT, "Please find attached invoice $invoiceNumber.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Invoice $invoiceNumber")
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "No app available to share PDF", Toast.LENGTH_SHORT).show()
        }
    }

    fun openInvoicePdf(context: Context, pdfFile: File) {
        val uri = getPdfUri(context, pdfFile)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            // Fall back to share sheet when emulator/device has no PDF viewer app installed
            shareInvoicePdf(context, pdfFile, pdfFile.nameWithoutExtension)
        }
    }

    suspend fun copyPdfToUri(context: Context, pdfFile: File, destination: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(destination)?.use { out ->
                    pdfFile.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Unable to open destination file.")
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // --- Thermal Receipt-Style Cash Memo PDF (80mm / 226pt wide, dynamic height) ---

    private const val CASH_MEMO_WIDTH = 226
    private const val CASH_MEMO_MARGIN = 14f
    private const val CASH_MEMO_CONTENT_WIDTH = CASH_MEMO_WIDTH - (CASH_MEMO_MARGIN * 2f)

    suspend fun generateCashMemoPdf(
        context: Context,
        invoice: Invoice,
        profile: BusinessProfile?,
        shopName: String? = null,
        shopAddress: String? = null,
        shopPhone: String? = null,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val savedShop = ShopPreferences.load(context)
            val currency = profile?.currencySymbol?.ifBlank { "$" } ?: "$"
            val companyName = shopName?.takeIf { it.isNotBlank() }
                ?: profile?.companyName?.takeIf { it.isNotBlank() }
                ?: savedShop.shopName
            val resolvedAddress = shopAddress?.takeIf { it.isNotBlank() }
                ?: profile?.address?.takeIf { it.isNotBlank() }
                ?: savedShop.shopAddress
            val resolvedPhone = shopPhone?.takeIf { it.isNotBlank() }
                ?: profile?.phone?.takeIf { it.isNotBlank() }
                ?: savedShop.shopPhone
            val marginLeft = CASH_MEMO_MARGIN
            val marginRight = CASH_MEMO_WIDTH - CASH_MEMO_MARGIN
            val contentW = CASH_MEMO_CONTENT_WIDTH
            val centerX = CASH_MEMO_WIDTH / 2f

            val boldType = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val normalType = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            val monoType = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            val monoBoldType = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)

            val storeNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_PRIMARY
                textSize = 12f
                typeface = boldType
                textAlign = Paint.Align.CENTER
            }
            val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_SECONDARY
                textSize = 7.5f
                typeface = normalType
                textAlign = Paint.Align.CENTER
            }
            val memoBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BRAND_DARK
                textSize = 9.5f
                typeface = boldType
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.08f
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_SECONDARY
                textSize = 7.5f
                typeface = normalType
                textAlign = Paint.Align.LEFT
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_PRIMARY
                textSize = 7.5f
                typeface = monoType
                textAlign = Paint.Align.RIGHT
            }
            val colHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_PRIMARY
                textSize = 7f
                typeface = boldType
            }
            val itemNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_PRIMARY
                textSize = 7.8f
                typeface = boldType
                textAlign = Paint.Align.LEFT
            }
            val itemSizeColorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(66, 66, 66)
                textSize = 6.8f
                typeface = boldType
                textAlign = Paint.Align.LEFT
            }
            val itemMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_SECONDARY
                textSize = 6.5f
                typeface = monoType
                textAlign = Paint.Align.LEFT
            }
            val itemAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_PRIMARY
                textSize = 7.5f
                typeface = monoType
                textAlign = Paint.Align.RIGHT
            }
            val grandLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_PRIMARY
                textSize = 9.5f
                typeface = boldType
                textAlign = Paint.Align.LEFT
            }
            val grandValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BRAND_DARK
                textSize = 9.5f
                typeface = monoBoldType
                textAlign = Paint.Align.RIGHT
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_SECONDARY
                textSize = 7f
                typeface = normalType
                textAlign = Paint.Align.CENTER
            }
            val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(160, 174, 168)
                strokeWidth = 0.8f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(3f, 2.5f), 0f)
            }
            val solidLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_PRIMARY
                strokeWidth = 1f
                style = Paint.Style.STROKE
            }

            // Pre-wrap variable text blocks so dynamic height matches rendered height exactly
            val storeLines = wrapText(companyName, storeNamePaint, contentW)
            val addressLines = resolvedAddress.takeIf { it.isNotBlank() }
                ?.let { wrapText(it, headerSubPaint, contentW) }.orEmpty()
            val phoneLine = resolvedPhone.takeIf { it.isNotBlank() }?.let { "Tel: $it" }
            val taxIdLine = profile?.taxId?.takeIf { it.isNotBlank() }?.let { "Tax/GST: $it" }
            val customerNameLines = wrapText(invoice.customerName.ifBlank { "Walk-in Customer" }, itemNamePaint, contentW - 46f)
            val noteText = invoice.notes.takeIf { it.isNotBlank() }
                ?: profile?.footerNote?.takeIf { it.isNotBlank() }
            val noteLines = noteText?.let { wrapText(it, footerPaint, contentW) }.orEmpty()

            data class WrappedMemoItem(
                val nameLines: List<String>,
                val sizeColorLines: List<String>,
                val detail: String,
                val qtyText: String,
                val totalText: String,
            )

            val wrappedItems = invoice.items.map { item ->
                val sc = item.formattedSizeColor
                WrappedMemoItem(
                    nameLines = wrapText(item.name, itemNamePaint, 114f),
                    sizeColorLines = if (sc.isNotBlank()) wrapText(sc, itemSizeColorPaint, contentW) else emptyList(),
                    detail = "${trimZero(item.qty.toDouble())} ${item.unit} x ${formatMoney(item.unitPrice, currency)}",
                    qtyText = trimZero(item.qty.toDouble()),
                    totalText = formatMoney(item.lineTotal, currency),
                )
            }

            val wrappedReturns = invoice.returnedItems.map { item ->
                val sc = item.formattedSizeColor
                WrappedMemoItem(
                    nameLines = wrapText(item.name, itemNamePaint, 114f),
                    sizeColorLines = if (sc.isNotBlank()) wrapText(sc, itemSizeColorPaint, contentW) else emptyList(),
                    detail = "${trimZero(item.qty.toDouble())} ${item.unit} x ${formatMoney(item.unitPrice, currency)}",
                    qtyText = trimZero(item.qty.toDouble()),
                    totalText = "-${formatMoney(item.lineTotal, currency)}",
                )
            }

            // Calculate exact thermal receipt height
            var estH = 18f // top padding
            estH += storeLines.size * 14f
            estH += addressLines.size * 9.5f
            if (phoneLine != null) estH += 9.5f
            if (taxIdLine != null) estH += 9.5f
            estH += 10f // gap before CASH MEMO title
            estH += 16f // CASH MEMO badge + gap
            estH += 10f // dashed rule
            estH += 11f // memo no
            estH += 11f // date/time
            estH += customerNameLines.size * 10f + 1f
            if (invoice.customerPhone.isNotBlank()) estH += 10f
            estH += 11f // payment + status
            estH += 10f // dashed rule
            estH += 13f // table header + rule
            if (wrappedItems.isEmpty()) {
                estH += 16f
            } else {
                for (wi in wrappedItems) {
                    estH += (wi.nameLines.size * 9.5f) + (wi.sizeColorLines.size * 9f) + 9.5f + 5f
                }
            }
            if (wrappedReturns.isNotEmpty()) {
                estH += 18f // returns header + rule
                for (wr in wrappedReturns) {
                    estH += (wr.nameLines.size * 9.5f) + (wr.sizeColorLines.size * 9f) + 9.5f + 5f
                }
            }
            estH += 10f // dashed rule
            estH += 12f // subtotal
            if (invoice.discountAmount > 0.009) estH += 12f
            if (invoice.taxAmount > 0.009) estH += 12f
            if (invoice.returnAmount > 0.009) estH += 12f
            if (invoice.loyaltyDiscount > 0.009) estH += 12f
            estH += 6f // gap before solid rule
            estH += 18f // TOTAL row
            val memoCashPaid = invoice.resolvedCashPaid
            val memoUpiPaid = invoice.resolvedUpiPaid
            estH += 10f // dashed rule before payment breakdown
            if (memoCashPaid > 0.009) estH += 12f
            if (memoUpiPaid > 0.009) estH += 12f
            if (memoCashPaid <= 0.009 && memoUpiPaid <= 0.009 && invoice.amountPaid > 0.009) estH += 12f
            if (invoice.balanceDue > 0.009) estH += 13f
            if (invoice.pointsEarned > 0L) estH += 12f
            estH += 12f // dashed rule
            estH += noteLines.size * 9.5f
            if (noteLines.isNotEmpty()) estH += 4f
            estH += 12f // Thank you!
            estH += 18f // bottom padding

            val pageHeight = maxOf(300, kotlin.math.ceil(estH).toInt())

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(CASH_MEMO_WIDTH, pageHeight, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var y = 20f

            // Store Header
            for (line in storeLines) {
                canvas.drawText(line, centerX, y, storeNamePaint)
                y += 14f
            }
            for (line in addressLines) {
                canvas.drawText(line, centerX, y, headerSubPaint)
                y += 9.5f
            }
            if (phoneLine != null) {
                canvas.drawText(phoneLine, centerX, y, headerSubPaint)
                y += 9.5f
            }
            if (taxIdLine != null) {
                canvas.drawText(taxIdLine, centerX, y, headerSubPaint)
                y += 9.5f
            }

            y += 6f
            val badgeRect = RectF(centerX - 48f, y - 9f, centerX + 48f, y + 4.5f)
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_TINT }
            canvas.drawRoundRect(badgeRect, 3f, 3f, badgeBg)
            canvas.drawText("CASH MEMO", centerX, y + 1f, memoBadgePaint)
            y += 13f

            canvas.drawLine(marginLeft, y, marginRight, y, dashPaint)
            y += 12f

            // Meta details
            canvas.drawText("Memo #", marginLeft, y, labelPaint)
            canvas.drawText(invoice.invoiceNumber, marginRight, y, valuePaint)
            y += 11f

            canvas.drawText("Date", marginLeft, y, labelPaint)
            canvas.drawText(truncateText(invoice.formattedDate, valuePaint, 138f), marginRight, y, valuePaint)
            y += 11f

            canvas.drawText("Customer", marginLeft, y, labelPaint)
            val custRightPaint = Paint(itemNamePaint).apply { textAlign = Paint.Align.RIGHT }
            customerNameLines.forEachIndexed { idx, line ->
                canvas.drawText(line, marginRight, y, custRightPaint)
                y += if (idx == customerNameLines.lastIndex) 11f else 10f
            }
            if (invoice.customerPhone.isNotBlank()) {
                canvas.drawText("Phone", marginLeft, y, labelPaint)
                canvas.drawText(invoice.customerPhone, marginRight, y, valuePaint)
                y += 10f
            }

            canvas.drawText("Mode / Status", marginLeft, y, labelPaint)
            val statusLabel = "${invoice.parsedPaymentMethod.label} • ${invoice.parsedStatus.label.uppercase()}"
            canvas.drawText(truncateText(statusLabel, valuePaint, 128f), marginRight, y, valuePaint)
            y += 8f

            canvas.drawLine(marginLeft, y, marginRight, y, dashPaint)
            y += 10f

            // Column headers
            val qtyRightX = marginLeft + 136f
            colHeaderPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("ITEM", marginLeft, y, colHeaderPaint)
            colHeaderPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("QTY", qtyRightX, y, colHeaderPaint)
            canvas.drawText("AMT", marginRight, y, colHeaderPaint)
            y += 4f
            canvas.drawLine(marginLeft, y, marginRight, y, dashPaint)
            y += 10f

            // Itemized lines
            if (wrappedItems.isEmpty()) {
                canvas.drawText("No line items", marginLeft, y, itemMetaPaint)
                y += 14f
            } else {
                val qtyValuePaint = Paint(itemAmountPaint).apply { textAlign = Paint.Align.RIGHT }
                for (wi in wrappedItems) {
                    val startItemY = y
                    wi.nameLines.forEachIndexed { idx, line ->
                        canvas.drawText(line, marginLeft, y, itemNamePaint)
                        if (idx == 0) {
                            canvas.drawText(wi.qtyText, qtyRightX, startItemY, qtyValuePaint)
                            canvas.drawText(wi.totalText, marginRight, startItemY, itemAmountPaint)
                        }
                        y += 9.5f
                    }
                    wi.sizeColorLines.forEach { scLine ->
                        canvas.drawText(scLine, marginLeft, y, itemSizeColorPaint)
                        y += 9f
                    }
                    canvas.drawText(wi.detail, marginLeft, y, itemMetaPaint)
                    y += 12f
                }
            }

            if (wrappedReturns.isNotEmpty()) {
                canvas.drawLine(marginLeft, y - 2f, marginRight, y - 2f, dashPaint)
                y += 9f
                val retHeaderPaint = Paint(colHeaderPaint).apply {
                    color = STATUS_DUE_FG
                    textAlign = Paint.Align.LEFT
                }
                canvas.drawText("RETURNED ITEMS", marginLeft, y, retHeaderPaint)
                y += 9f
                val qtyValuePaint = Paint(itemAmountPaint).apply {
                    color = STATUS_DUE_FG
                    textAlign = Paint.Align.RIGHT
                }
                for (wr in wrappedReturns) {
                    val startItemY = y
                    wr.nameLines.forEachIndexed { idx, line ->
                        canvas.drawText(line, marginLeft, y, itemNamePaint)
                        if (idx == 0) {
                            canvas.drawText(wr.qtyText, qtyRightX, startItemY, qtyValuePaint)
                            canvas.drawText(wr.totalText, marginRight, startItemY, qtyValuePaint)
                        }
                        y += 9.5f
                    }
                    wr.sizeColorLines.forEach { scLine ->
                        canvas.drawText(scLine, marginLeft, y, itemSizeColorPaint)
                        y += 9f
                    }
                    canvas.drawText(wr.detail, marginLeft, y, itemMetaPaint)
                    y += 12f
                }
            }

            y -= 2f
            canvas.drawLine(marginLeft, y, marginRight, y, dashPaint)
            y += 11f

            // Totals
            canvas.drawText("Subtotal", marginLeft, y, labelPaint)
            canvas.drawText(formatMoney(invoice.subtotal, currency), marginRight, y, valuePaint)
            y += 12f

            if (invoice.discountAmount > 0.009) {
                val discLabel = if (invoice.parsedDiscountType == DiscountType.PERCENT) {
                    "Discount (${trimZero(invoice.discountValue)}%)"
                } else {
                    "Discount"
                }
                canvas.drawText(discLabel, marginLeft, y, labelPaint)
                canvas.drawText("-${formatMoney(invoice.discountAmount, currency)}", marginRight, y, valuePaint)
                y += 12f
            }

            if (invoice.taxAmount > 0.009) {
                canvas.drawText("Tax / GST", marginLeft, y, labelPaint)
                canvas.drawText(formatMoney(invoice.taxAmount, currency), marginRight, y, valuePaint)
                y += 12f
            }

            if (invoice.returnAmount > 0.009) {
                val retLabelPaint = Paint(labelPaint).apply { color = STATUS_DUE_FG }
                val retValuePaint = Paint(valuePaint).apply { color = STATUS_DUE_FG }
                canvas.drawText("Return Amount", marginLeft, y, retLabelPaint)
                canvas.drawText("-${formatMoney(invoice.returnAmount, currency)}", marginRight, y, retValuePaint)
                y += 12f
            }

            if (invoice.loyaltyDiscount > 0.009) {
                val loyLabelPaint = Paint(labelPaint).apply { color = BRAND_EMERALD }
                val loyValuePaint = Paint(valuePaint).apply { color = BRAND_EMERALD }
                val ptsSuffix = if (invoice.redeemedPoints > 0L) " (${invoice.redeemedPoints} pts)" else ""
                canvas.drawText("Loyalty Redeemed$ptsSuffix", marginLeft, y, loyLabelPaint)
                canvas.drawText("-${formatMoney(invoice.loyaltyDiscount, currency)}", marginRight, y, loyValuePaint)
                y += 12f
            }

            y -= 2f
            canvas.drawLine(marginLeft, y, marginRight, y, solidLinePaint)
            y += 13f

            canvas.drawText("NET PAYABLE", marginLeft, y, grandLabelPaint)
            canvas.drawText(formatMoney(invoice.grandTotal, currency), marginRight, y, grandValuePaint)
            y += 9f

            // Dashed divider before Payment Breakdown
            canvas.drawLine(marginLeft, y, marginRight, y, dashPaint)
            y += 10f

            fun formatBreakdownAmount(amount: Double): String =
                if (currency == "₹" || currency.trim() == "Rs.") {
                    "Rs. ${kotlin.math.round(amount).toLong()}"
                } else {
                    formatMoney(amount, currency)
                }

            val breakdownPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_PRIMARY
                textSize = 9f
                typeface = normalType
                textAlign = Paint.Align.LEFT
            }
            val breakdownValuePaint = Paint(breakdownPaint).apply {
                textAlign = Paint.Align.RIGHT
                typeface = monoType
            }
            val breakdownBoldPaint = Paint(breakdownPaint).apply {
                typeface = boldType
                color = STATUS_DUE_FG
            }
            val breakdownBoldValuePaint = Paint(breakdownValuePaint).apply {
                typeface = monoBoldType
                color = STATUS_DUE_FG
            }

            if (memoCashPaid > 0.009) {
                canvas.drawText("Cash Paid:", marginLeft, y, breakdownPaint)
                canvas.drawText(formatBreakdownAmount(memoCashPaid), marginRight, y, breakdownValuePaint)
                y += 12f
            }
            if (memoUpiPaid > 0.009) {
                canvas.drawText("UPI Paid:", marginLeft, y, breakdownPaint)
                canvas.drawText(formatBreakdownAmount(memoUpiPaid), marginRight, y, breakdownValuePaint)
                y += 12f
            }
            if (memoCashPaid <= 0.009 && memoUpiPaid <= 0.009 && invoice.amountPaid > 0.009) {
                canvas.drawText("Paid (${invoice.parsedPaymentMethod.label}):", marginLeft, y, breakdownPaint)
                canvas.drawText(formatBreakdownAmount(invoice.amountPaid), marginRight, y, breakdownValuePaint)
                y += 12f
            }
            if (invoice.balanceDue > 0.009) {
                canvas.drawText("Balance / Udhaar:", marginLeft, y, breakdownBoldPaint)
                canvas.drawText(formatBreakdownAmount(invoice.balanceDue), marginRight, y, breakdownBoldValuePaint)
                y += 12.5f
            }
            if (invoice.pointsEarned > 0L) {
                val earnPaint = Paint(labelPaint).apply { color = BRAND_EMERALD }
                val earnValPaint = Paint(valuePaint).apply {
                    color = BRAND_EMERALD
                    typeface = monoBoldType
                }
                canvas.drawText("Loyalty Points Earned:", marginLeft, y, earnPaint)
                canvas.drawText("+${invoice.pointsEarned} pts", marginRight, y, earnValPaint)
                y += 12f
            }

            y -= 2f
            canvas.drawLine(marginLeft, y, marginRight, y, dashPaint)
            y += 11f

            // Footer
            for (line in noteLines) {
                canvas.drawText(line, centerX, y, footerPaint)
                y += 9.5f
            }
            if (noteLines.isNotEmpty()) y += 2f
            val thanksPaint = Paint(footerPaint).apply {
                color = INK_PRIMARY
                typeface = boldType
            }
            canvas.drawText("Thank you! Visit again.", centerX, y, thanksPaint)

            doc.finishPage(page)

            val outputDir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val safeName = invoice.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(outputDir, "CashMemo_${safeName}.pdf")
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            doc.close()

            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareCashMemoPdf(context: Context, pdfFile: File, invoiceNumber: String) {
        val uri = getPdfUri(context, pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Cash Memo $invoiceNumber")
            putExtra(Intent.EXTRA_TEXT, "Please find attached cash memo $invoiceNumber.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Cash Memo $invoiceNumber")
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "No app available to share Cash Memo PDF", Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun generateAndShareCashMemo(
        context: Context,
        invoice: Invoice,
        profile: BusinessProfile? = null,
        shopName: String? = null,
        shopAddress: String? = null,
        shopPhone: String? = null,
    ): Result<File> {
        val result = generateCashMemoPdf(
            context = context.applicationContext,
            invoice = invoice,
            profile = profile,
            shopName = shopName,
            shopAddress = shopAddress,
            shopPhone = shopPhone,
        )
        result.onSuccess { pdfFile ->
            withContext(Dispatchers.Main) {
                shareCashMemoPdf(context, pdfFile, invoice.invoiceNumber)
            }
        }
        return result
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            Toast.makeText(context, "Printing is not supported on this device.", Toast.LENGTH_SHORT).show()
            return
        }
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?,
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Unable to open print output.")
                    return
                }
                try {
                    pdfFile.inputStream().use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            val buffer = ByteArray(8192)
                            var bytesRead: Int
                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                if (cancellationSignal?.isCanceled == true) {
                                    callback?.onWriteCancelled()
                                    return
                                }
                                output.write(buffer, 0, bytesRead)
                            }
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage ?: "Print error")
                }
            }
        }
        try {
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open print dialog", Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun printCashMemoDirectly(
        context: Context,
        invoice: Invoice,
        profile: BusinessProfile? = null,
        shopName: String? = null,
        shopAddress: String? = null,
        shopPhone: String? = null,
    ): Result<File> {
        val result = generateCashMemoPdf(
            context = context.applicationContext,
            invoice = invoice,
            profile = profile,
            shopName = shopName,
            shopAddress = shopAddress,
            shopPhone = shopPhone,
        )
        result.onSuccess { pdfFile ->
            withContext(Dispatchers.Main) {
                printPdfFile(context, pdfFile, "Cash Memo ${invoice.invoiceNumber}")
            }
        }
        return result
    }

    // --- Business Summary Report PDF (A4) ---

    suspend fun generateReportPdf(
        context: Context,
        summary: ReportSummary,
        profile: BusinessProfile?,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val savedShop = ShopPreferences.load(context)
            val currency = profile?.currencySymbol?.ifBlank { "₹" } ?: "₹"
            val companyName = profile?.companyName?.takeIf { it.isNotBlank() } ?: savedShop.shopName
            val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val boldType = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val normalType = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            val monoBold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            val monoNorm = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)

            // Header band
            val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_DARK }
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, headerBg)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = boldType
            }
            val subWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(209, 242, 229)
                textSize = 10f
                typeface = normalType
            }
            canvas.drawText(truncateText(companyName, titlePaint, 360f), MARGIN_LEFT, 42f, titlePaint)
            canvas.drawText("Business Summary Report • ${summary.rangeLabel}", MARGIN_LEFT, 62f, subWhitePaint)
            canvas.drawText("Generated: $generatedAt", MARGIN_LEFT, 78f, subWhitePaint)

            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BRAND_DARK
                textSize = 11.5f
                typeface = boldType
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_SECONDARY
                textSize = 10f
                typeface = normalType
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_PRIMARY
                textSize = 10f
                typeface = monoBold
                textAlign = Paint.Align.RIGHT
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER_LIGHT
                strokeWidth = 1f
                style = Paint.Style.STROKE
            }
            val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ROW_ALT }

            var y = 126f
            canvas.drawText("Profit & Cash Flow Summary", MARGIN_LEFT, y, sectionPaint)
            y += 10f

            val cardRect = RectF(MARGIN_LEFT, y, MARGIN_RIGHT, y + 118f)
            canvas.drawRoundRect(cardRect, 8f, 8f, tintPaint)
            canvas.drawRoundRect(cardRect, 8f, 8f, borderPaint)

            var cy = y + 22f
            fun drawKv(label: String, value: String, valueColor: Int = INK_PRIMARY) {
                canvas.drawText(label, MARGIN_LEFT + 14f, cy, labelPaint)
                valPaint.color = valueColor
                canvas.drawText(value, MARGIN_RIGHT - 14f, cy, valPaint)
                cy += 21f
            }

            drawKv("Total Sales (${summary.invoiceCount} invoices)", formatMoney(summary.totalSales, currency), BRAND_EMERALD)
            drawKv("Amount Collected", formatMoney(summary.totalCollected, currency), BRAND_EMERALD)
            drawKv("Pending Bill Dues", formatMoney(summary.totalPendingDues, currency), STATUS_DUE_FG)
            drawKv("Total Expenses & Payroll", formatMoney(summary.totalExpenses, currency), STATUS_DUE_FG)
            drawKv(
                "Net Cash Flow (Collected − Expenses)",
                formatMoney(summary.netCashFlow, currency),
                if (summary.netCashFlow >= 0.0) BRAND_DARK else STATUS_DUE_FG,
            )

            y += 146f

            // Payment Breakdown
            canvas.drawText("Sales by Payment Mode", MARGIN_LEFT, y, sectionPaint)
            y += 14f
            if (summary.paymentBreakdown.isEmpty()) {
                canvas.drawText("No sales recorded for this period.", MARGIN_LEFT, y + 4f, labelPaint)
                y += 22f
            } else {
                for ((method, amount) in summary.paymentBreakdown) {
                    canvas.drawText(method.label, MARGIN_LEFT + 6f, y + 4f, labelPaint)
                    valPaint.color = INK_PRIMARY
                    valPaint.typeface = monoNorm
                    canvas.drawText(formatMoney(amount, currency), MARGIN_RIGHT - 6f, y + 4f, valPaint)
                    valPaint.typeface = monoBold
                    y += 18f
                }
            }

            y += 14f
            canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, borderPaint)
            y += 20f

            // Expense Breakdown
            canvas.drawText("Expenses by Category", MARGIN_LEFT, y, sectionPaint)
            y += 14f
            if (summary.expenseBreakdown.isEmpty()) {
                canvas.drawText("No expenses recorded for this period.", MARGIN_LEFT, y + 4f, labelPaint)
                y += 22f
            } else {
                for ((cat, amount) in summary.expenseBreakdown.take(8)) {
                    canvas.drawText(cat, MARGIN_LEFT + 6f, y + 4f, labelPaint)
                    valPaint.color = STATUS_DUE_FG
                    canvas.drawText(formatMoney(amount, currency), MARGIN_RIGHT - 6f, y + 4f, valPaint)
                    y += 18f
                }
            }

            y += 14f
            canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, borderPaint)
            y += 20f

            // Top Products
            canvas.drawText("Top Selling Products", MARGIN_LEFT, y, sectionPaint)
            y += 14f
            if (summary.topProducts.isEmpty()) {
                canvas.drawText("No product sales recorded for this period.", MARGIN_LEFT, y + 4f, labelPaint)
                y += 22f
            } else {
                for ((name, qty, rev) in summary.topProducts) {
                    canvas.drawText(truncateText("$name  (x$qty)", labelPaint, 340f), MARGIN_LEFT + 6f, y + 4f, labelPaint)
                    valPaint.color = BRAND_EMERALD
                    canvas.drawText(formatMoney(rev, currency), MARGIN_RIGHT - 6f, y + 4f, valPaint)
                    y += 18f
                }
            }

            y += 14f
            canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, borderPaint)
            y += 20f

            // Snapshot
            canvas.drawText("Current Business Snapshot", MARGIN_LEFT, y, sectionPaint)
            y += 18f
            val snapItems = listOf(
                "Inventory Cost Value" to formatMoney(summary.stockCostValue, currency),
                "Inventory Retail Value" to formatMoney(summary.stockRetailValue, currency),
                "Low-Stock Alerts" to "${summary.lowStockCount} items",
                "Total Customer Dues" to formatMoney(summary.customerDuesTotal, currency),
            )
            for ((lbl, vl) in snapItems) {
                canvas.drawText(lbl, MARGIN_LEFT + 6f, y, labelPaint)
                valPaint.color = INK_PRIMARY
                canvas.drawText(vl, MARGIN_RIGHT - 6f, y, valPaint)
                y += 18f
            }

            // Footer
            val footerY = PAGE_HEIGHT - 30f
            canvas.drawLine(MARGIN_LEFT, footerY - 12f, MARGIN_RIGHT, footerY - 12f, borderPaint)
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_SECONDARY
                textSize = 8f
                typeface = normalType
            }
            canvas.drawText("Generated from local BillStock records • $companyName", MARGIN_LEFT, footerY, footerPaint)

            doc.finishPage(page)

            val outputDir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val safeRange = summary.rangeLabel.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(outputDir, "Report_${safeRange}.pdf")
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            doc.close()

            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareReportPdf(context: Context, pdfFile: File, rangeLabel: String) {
        val uri = getPdfUri(context, pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Business Report — $rangeLabel")
            putExtra(Intent.EXTRA_TEXT, "Please find attached the business summary report ($rangeLabel).")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Report ($rangeLabel)")
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "No app available to share report PDF", Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun generateAndShareReportPdf(
        context: Context,
        summary: ReportSummary,
        profile: BusinessProfile? = null,
    ): Result<File> {
        val result = generateReportPdf(context.applicationContext, summary, profile)
        result.onSuccess { pdfFile ->
            withContext(Dispatchers.Main) {
                shareReportPdf(context, pdfFile, summary.rangeLabel)
            }
        }
        return result
    }
}
