package com.example.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
import com.example.data.model.formatMoney
import com.example.pdf.LabelPrintItem
import com.example.ui.components.QuantityStepper
import com.example.ui.theme.JetBrainsMono

@Composable
fun LabelPrintSheet(
    products: List<Product>,
    currency: String,
    isPrinting: Boolean,
    onPrint: (List<LabelPrintItem>) -> Unit,
) {
    val labelCounts = remember(products) {
        mutableStateMapOf<String, Int>().apply {
            products.forEach { put(it.id, if (it.stockQty > 0L) 1 else 0) }
        }
    }

    val totalLabels = labelCounts.values.sum()
    val estimatedPages = if (totalLabels == 0) 0 else ((totalLabels + 23) / 24)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.QrCode2,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Print Barcode Labels",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "A4 grid (24 stickers/page) with shop name, Size | Color, price & Code 128 barcode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$totalLabels label${if (totalLabels == 1) "" else "s"} • $estimatedPages page${if (estimatedPages == 1) "" else "s"}",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        products.forEach { p ->
                            labelCounts[p.id] = p.stockQty.toInt().coerceIn(0, 50)
                        }
                    },
                ) {
                    Text("Match Stock")
                }
                TextButton(
                    onClick = {
                        products.forEach { p -> labelCounts[p.id] = 0 }
                    },
                ) {
                    Text("Clear")
                }
            }
        }

        if (products.isEmpty()) {
            Text(
                text = "Add products to Inventory first to print barcode labels.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(products, key = { it.id }) { product ->
                    val count = labelCounts[product.id] ?: 0
                    val codeLabel = product.barcode.ifBlank { product.sku.ifBlank { product.id.take(8).uppercase() } }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (count > 0) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            if (count > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = count > 0,
                                onCheckedChange = { checked ->
                                    labelCounts[product.id] = if (checked) 1 else 0
                                },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${formatMoney(product.sellPrice, currency)} • Code: $codeLabel",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            QuantityStepper(
                                qty = count.toLong(),
                                onDecrement = {
                                    labelCounts[product.id] = (count - 1).coerceAtLeast(0)
                                },
                                onIncrement = {
                                    labelCounts[product.id] = (count + 1).coerceAtMost(200)
                                },
                                decrementContentDescription = "Fewer labels for ${product.name}",
                                incrementContentDescription = "More labels for ${product.name}",
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = {
                val items = products.mapNotNull { p ->
                    val c = labelCounts[p.id] ?: 0
                    if (c > 0) LabelPrintItem(product = p, count = c) else null
                }
                onPrint(items)
            },
            enabled = totalLabels > 0 && !isPrinting,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("print_barcode_labels_confirm_button"),
        ) {
            if (isPrinting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Preparing Label Sheet…")
            } else {
                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Print $totalLabels Labels")
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}
