package com.example.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import com.example.data.model.BusinessProfile
import com.example.data.model.Product
import com.example.data.model.formatMoney
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LabelPrintItem(
    val product: Product,
    val count: Int,
) {
    val effectiveBarcode: String
        get() = product.barcode.trim()
            .ifBlank { product.sku.trim() }
            .ifBlank { product.id.take(8).uppercase() }
}

/**
 * Generates printable A4 sticker label sheets (3 columns x 8 rows = 24 labels per page)
 * containing shop name, item name, Size | Color, MRP/price, and vector Code 128 barcodes.
 */
object LabelPdfService {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val COLS = 3
    private const val ROWS = 8
    private const val LABELS_PER_PAGE = COLS * ROWS

    private const val MARGIN_X = 20f
    private const val MARGIN_Y = 24f
    private const val GAP_X = 10f
    private const val GAP_Y = 8f

    suspend fun generateAndPrintLabels(
        context: Context,
        items: List<LabelPrintItem>,
        profile: BusinessProfile?,
    ): Result<File> {
        val result = withContext(Dispatchers.IO) {
            try {
                val expanded = mutableListOf<LabelPrintItem>()
                items.forEach { item ->
                    repeat(item.count.coerceIn(0, 200)) {
                        expanded.add(item)
                    }
                }
                if (expanded.isEmpty()) {
                    return@withContext Result.failure(IllegalArgumentException("Select at least one label to print."))
                }

                val currency = profile?.currencySymbol?.ifBlank { "₹" } ?: "₹"
                val shopName = profile?.companyName?.ifBlank { "BillStock Store" } ?: "BillStock Store"

                val cellW = (PAGE_WIDTH - 2 * MARGIN_X - (COLS - 1) * GAP_X) / COLS
                val cellH = (PAGE_HEIGHT - 2 * MARGIN_Y - (ROWS - 1) * GAP_Y) / ROWS

                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(185, 198, 192)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.7f
                    pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
                }
                val shopPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(11, 110, 79)
                    textSize = 7.2f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(20, 29, 26)
                    textSize = 8.4f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(77, 94, 88)
                    textSize = 7.0f
                    textAlign = Paint.Align.CENTER
                }
                val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(20, 29, 26)
                    textSize = 9.8f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(60, 60, 60)
                    textSize = 6.8f
                    typeface = Typeface.MONOSPACE
                    textAlign = Paint.Align.CENTER
                }

                val doc = PdfDocument()
                val chunks = expanded.chunked(LABELS_PER_PAGE)
                chunks.forEachIndexed { pageIndex, pageLabels ->
                    val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
                    val page = doc.startPage(pageInfo)
                    val canvas = page.canvas

                    pageLabels.forEachIndexed { idx, label ->
                        val col = idx % COLS
                        val row = idx / COLS
                        val left = MARGIN_X + col * (cellW + GAP_X)
                        val top = MARGIN_Y + row * (cellH + GAP_Y)
                        val rect = RectF(left, top, left + cellW, top + cellH)
                        canvas.drawRoundRect(rect, 5f, 5f, borderPaint)

                        val centerX = left + cellW / 2f
                        val maxTextW = cellW - 14f

                        val shopText = TextUtils.ellipsize(shopName.uppercase(), shopPaint, maxTextW, TextUtils.TruncateAt.END).toString()
                        canvas.drawText(shopText, centerX, top + 12f, shopPaint)

                        val prodText = TextUtils.ellipsize(label.product.name, namePaint, maxTextW, TextUtils.TruncateAt.END).toString()
                        canvas.drawText(prodText, centerX, top + 23f, namePaint)

                        val metaParts = buildList {
                            if (label.product.size.isNotBlank()) add("Size: ${label.product.size}")
                            if (label.product.color.isNotBlank()) add(label.product.color)
                        }
                        if (metaParts.isNotEmpty()) {
                            val metaText = TextUtils.ellipsize(metaParts.joinToString(" | "), metaPaint, maxTextW, TextUtils.TruncateAt.END).toString()
                            canvas.drawText(metaText, centerX, top + 33f, metaPaint)
                        }

                        canvas.drawText(
                            formatMoney(label.product.sellPrice, currency),
                            centerX,
                            top + 45f,
                            pricePaint,
                        )

                        val barcodeText = label.effectiveBarcode
                        Code128Barcode.drawBarcode(
                            canvas = canvas,
                            text = barcodeText,
                            left = left + 12f,
                            top = top + 50f,
                            width = cellW - 24f,
                            height = 28f,
                        )
                        canvas.drawText(barcodeText, centerX, top + 87f, codePaint)
                    }

                    doc.finishPage(page)
                }

                val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
                val file = File(dir, "BillStock_Barcode_Labels_${System.currentTimeMillis()}.pdf")
                FileOutputStream(file).use { doc.writeTo(it) }
                doc.close()
                Result.success(file)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        result.onSuccess { file ->
            PdfService.printPdfFile(context, file, "BillStock Barcode Labels")
        }
        return result
    }
}
