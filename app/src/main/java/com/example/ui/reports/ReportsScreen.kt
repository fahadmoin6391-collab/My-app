package com.example.ui.reports

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiInsightsUiState
import com.example.ai.ReorderSuggestion
import com.example.data.model.BusinessProfile
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.Invoice
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.data.model.formatMoney
import com.example.data.model.roundMoney
import com.example.ui.components.MetricKpiCard
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

enum class ReportRange(val label: String) {
    TODAY("Today"),
    LAST_7_DAYS("7 Days"),
    THIS_MONTH("This Month"),
    ALL_TIME("All Time");

    fun startMillis(): Long {
        val cal = Calendar.getInstance()
        return when (this) {
            TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            LAST_7_DAYS -> {
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            ALL_TIME -> 0L
        }
    }
}

data class DailyTrendPoint(
    val label: String,
    val sales: Double,
    val expenses: Double,
)

data class ReportSummary(
    val rangeLabel: String,
    val invoiceCount: Int,
    val totalSales: Double,
    val totalCollected: Double,
    val totalPendingDues: Double,
    val totalExpenses: Double,
    val netCashFlow: Double,
    val netProfitEstimate: Double,
    val stockCostValue: Double,
    val stockRetailValue: Double,
    val lowStockCount: Int,
    val customerDuesTotal: Double,
    val paymentBreakdown: List<Pair<PaymentMethod, Double>>,
    val expenseBreakdown: List<Pair<String, Double>>,
    val topProducts: List<Triple<String, Long, Double>>,
    val dailyTrend: List<DailyTrendPoint>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    invoicesState: UiState<List<Invoice>>,
    productsState: UiState<List<Product>>,
    customersState: UiState<List<Customer>>,
    expensesState: UiState<List<Expense>>,
    profile: BusinessProfile?,
    isGeneratingPdf: Boolean,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onShareReportPdf: (ReportSummary) -> Unit,
    aiInsightsState: AiInsightsUiState = AiInsightsUiState.Idle,
    onGenerateAiInsights: () -> Unit = {},
    onCreateDraftPo: (ReorderSuggestion) -> Unit = {},
) {
    BackHandler(onBack = onNavigateBack)

    val currency = profile?.currencySymbol ?: "₹"
    var selectedRange by remember { mutableStateOf(ReportRange.THIS_MONTH) }

    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()

    val isLoading = invoicesState is UiState.Loading ||
        productsState is UiState.Loading ||
        customersState is UiState.Loading ||
        expensesState is UiState.Loading

    val summary = remember(invoices, products, customers, expenses, selectedRange) {
        computeReportSummary(
            invoices = invoices,
            products = products,
            customers = customers,
            expenses = expenses,
            range = selectedRange,
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Reports & Profit",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reports_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onShareReportPdf(summary) },
                        enabled = !isGeneratingPdf,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reports_share_pdf_action"),
                    ) {
                        if (isGeneratingPdf) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share Report PDF",
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Range filter row
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReportRange.entries.forEach { range ->
                            FilterChip(
                                selected = selectedRange == range,
                                onClick = { selectedRange = range },
                                label = { Text(range.label) },
                                modifier = Modifier.testTag("report_range_${range.name.lowercase()}"),
                            )
                        }
                    }
                }

                // Hero Profit & Loss Card
                item {
                    HeroProfitLossCard(summary = summary, currency = currency)
                }

                // Quick KPI Strip
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MetricKpiCard(
                            label = "Collected",
                            value = formatMoney(summary.totalCollected, currency),
                            icon = Icons.Rounded.Payments,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MetricKpiCard(
                            label = "Bills Due",
                            value = formatMoney(summary.totalPendingDues, currency),
                            icon = Icons.Rounded.WarningAmber,
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // AI Business Insights & Low-Stock Reorder Suggestions
                item {
                    AiInsightsSectionCard(
                        state = aiInsightsState,
                        onGenerate = onGenerateAiInsights,
                        onCreateDraftPo = onCreateDraftPo,
                    )
                }

                // 7-day Sales vs Expenses Bar Chart
                item {
                    SalesExpensesTrendCard(
                        points = summary.dailyTrend,
                        currency = currency,
                    )
                }

                // Payment Methods Breakdown
                item {
                    PaymentBreakdownCard(
                        breakdown = summary.paymentBreakdown,
                        totalCollected = summary.totalSales,
                        currency = currency,
                    )
                }

                // Expense Categories Breakdown
                item {
                    ExpenseBreakdownCard(
                        breakdown = summary.expenseBreakdown,
                        totalExpenses = summary.totalExpenses,
                        currency = currency,
                    )
                }

                // Top Selling Products
                item {
                    TopProductsCard(
                        topProducts = summary.topProducts,
                        currency = currency,
                    )
                }

                // Inventory & Customer Ledger Snapshot
                item {
                    BusinessSnapshotCard(
                        summary = summary,
                        currency = currency,
                    )
                }

                // Export / Share PDF button
                item {
                    Button(
                        onClick = { onShareReportPdf(summary) },
                        enabled = !isGeneratingPdf,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("reports_export_pdf_button"),
                    ) {
                        if (isGeneratingPdf) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generating Report PDF…")
                        } else {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Share Business Report PDF")
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun HeroProfitLossCard(
    summary: ReportSummary,
    currency: String,
) {
    val positiveFlow = summary.netCashFlow >= 0.0
    val primaryColor = MaterialTheme.colorScheme.primary
    val expenseColor = MaterialTheme.colorScheme.error
    val maxVal = max(1.0, max(summary.totalSales, summary.totalExpenses))

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Net Cash Flow • ${summary.rangeLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = formatMoney(summary.netCashFlow, currency),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (positiveFlow) primaryColor else expenseColor,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (positiveFlow) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (positiveFlow) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                            contentDescription = null,
                            tint = if (positiveFlow) primaryColor else expenseColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // Proportional visual comparison bars
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Sales (${summary.invoiceCount} bills)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = formatMoney(summary.totalSales, currency),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = primaryColor,
                    )
                }
                LinearProgressIndicator(
                    progress = { (summary.totalSales / maxVal).toFloat().coerceIn(0f, 1f) },
                    color = primaryColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(99.dp)),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Expenses & Payroll",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = formatMoney(summary.totalExpenses, currency),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = expenseColor,
                    )
                }
                LinearProgressIndicator(
                    progress = { (summary.totalExpenses / maxVal).toFloat().coerceIn(0f, 1f) },
                    color = expenseColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(99.dp)),
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Sales − Expenses (accrual)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatMoney(summary.netProfitEstimate, currency),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (summary.netProfitEstimate >= 0.0) primaryColor else expenseColor,
                )
            }
        }
    }
}

@Composable
private fun SalesExpensesTrendCard(
    points: List<DailyTrendPoint>,
    currency: String,
) {
    val salesColor = MaterialTheme.colorScheme.primary
    val expenseColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxVal = remember(points) {
        max(1.0, points.maxOfOrNull { max(it.sales, it.expenses) } ?: 1.0)
    }
    val hasAnyActivity = remember(points) {
        points.any { it.sales > 0.0 || it.expenses > 0.0 }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Last 7 Days Trend",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(color = salesColor, label = "Sales")
                    LegendDot(color = expenseColor, label = "Expenses")
                }
            }

            if (!hasAnyActivity) {
                Text(
                    text = "Create bills or log expenses to see your 7-day sales vs expenses chart.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                ) {
                    val w = size.width
                    val h = size.height
                    val bottomPadding = 6f
                    val chartH = h - bottomPadding

                    // Subtle baseline and mid grid lines
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, chartH),
                        end = Offset(w, chartH),
                        strokeWidth = 1.5f,
                    )
                    drawLine(
                        color = gridColor.copy(alpha = 0.5f),
                        start = Offset(0f, chartH / 2f),
                        end = Offset(w, chartH / 2f),
                        strokeWidth = 1f,
                    )

                    val slotW = w / points.size.coerceAtLeast(1)
                    val barW = (slotW * 0.28f).coerceAtMost(26f)
                    val gap = barW * 0.25f

                    points.forEachIndexed { idx, point ->
                        val centerX = slotW * idx + slotW / 2f

                        val salesH = ((point.sales / maxVal) * (chartH - 8f)).toFloat()
                        if (salesH > 0f) {
                            drawRoundRect(
                                color = salesColor,
                                topLeft = Offset(centerX - barW - gap / 2f, chartH - salesH),
                                size = Size(barW, salesH),
                                cornerRadius = CornerRadius(6f, 6f),
                            )
                        }

                        val expH = ((point.expenses / maxVal) * (chartH - 8f)).toFloat()
                        if (expH > 0f) {
                            drawRoundRect(
                                color = expenseColor,
                                topLeft = Offset(centerX + gap / 2f, chartH - expH),
                                size = Size(barW, expH),
                                cornerRadius = CornerRadius(6f, 6f),
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    points.forEach { p ->
                        Text(
                            text = p.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Text(
                    text = "Peak day: ${formatMoney(maxVal, currency)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PaymentBreakdownCard(
    breakdown: List<Pair<PaymentMethod, Double>>,
    totalCollected: Double,
    currency: String,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Sales by Payment Mode",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            if (totalCollected <= 0.009) {
                Text(
                    text = "No sales recorded for this period yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                breakdown.forEach { (method, amount) ->
                    val ratio = (amount / totalCollected).toFloat().coerceIn(0f, 1f)
                    BreakdownRow(
                        label = method.label,
                        amountText = formatMoney(amount, currency),
                        percent = (ratio * 100f).toInt(),
                        ratio = ratio,
                        barColor = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpenseBreakdownCard(
    breakdown: List<Pair<String, Double>>,
    totalExpenses: Double,
    currency: String,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Expenses by Category",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            if (breakdown.isEmpty() || totalExpenses <= 0.009) {
                Text(
                    text = "No expenses logged for this period yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                breakdown.forEach { (category, amount) ->
                    val ratio = (amount / totalExpenses).toFloat().coerceIn(0f, 1f)
                    BreakdownRow(
                        label = category,
                        amountText = formatMoney(amount, currency),
                        percent = (ratio * 100f).toInt(),
                        ratio = ratio,
                        barColor = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakdownRow(
    label: String,
    amountText: String,
    percent: Int,
    ratio: Float,
    barColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$label ($percent%)",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = amountText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
        LinearProgressIndicator(
            progress = { ratio },
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp)),
        )
    }
}

@Composable
private fun TopProductsCard(
    topProducts: List<Triple<String, Long, Double>>,
    currency: String,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Top Selling Products",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            if (topProducts.isEmpty()) {
                Text(
                    text = "Top products will appear here once invoices are created.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                topProducts.forEachIndexed { index, (name, qty, revenue) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(26.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$qty sold",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = formatMoney(revenue, currency),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (index < topProducts.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
}

@Composable
private fun BusinessSnapshotCard(
    summary: ReportSummary,
    currency: String,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Inventory2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Current Business Snapshot",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            SnapshotRow("Stock Cost Value", formatMoney(summary.stockCostValue, currency))
            SnapshotRow("Stock Retail Value", formatMoney(summary.stockRetailValue, currency))
            SnapshotRow("Low-Stock Alerts", "${summary.lowStockCount} items")
            SnapshotRow("Total Customer Dues", formatMoney(summary.customerDuesTotal, currency))
        }
    }
}

@Composable
private fun SnapshotRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

private fun computeReportSummary(
    invoices: List<Invoice>,
    products: List<Product>,
    customers: List<Customer>,
    expenses: List<Expense>,
    range: ReportRange,
): ReportSummary {
    val startMs = range.startMillis()
    val filteredInvoices = invoices.filter { it.createdAt >= startMs }
    val filteredExpenses = expenses.filter { it.dateMillis >= startMs }

    val totalSales = filteredInvoices.sumOf { it.grandTotal }.roundMoney()
    val totalCollected = filteredInvoices.sumOf { it.amountPaid }.roundMoney()
    val totalPendingDues = filteredInvoices.sumOf { it.balanceDue }.roundMoney()
    val totalExpenses = filteredExpenses.sumOf { it.amount }.roundMoney()
    val netCashFlow = (totalCollected - totalExpenses).roundMoney()
    val netProfitEstimate = (totalSales - totalExpenses).roundMoney()

    val paymentBreakdown = PaymentMethod.entries.map { method ->
        method to filteredInvoices
            .filter { it.parsedPaymentMethod == method }
            .sumOf { it.grandTotal }
            .roundMoney()
    }.filter { it.second > 0.009 }
        .sortedByDescending { it.second }

    val expenseBreakdown = filteredExpenses
        .groupBy { it.parsedCategory.label }
        .map { (cat, list) -> cat to list.sumOf { it.amount }.roundMoney() }
        .sortedByDescending { it.second }

    val productTotals = mutableMapOf<String, Pair<Long, Double>>()
    for (inv in filteredInvoices) {
        for (item in inv.items) {
            val prev = productTotals[item.name] ?: (0L to 0.0)
            productTotals[item.name] = (prev.first + item.qty) to (prev.second + item.lineTotal).roundMoney()
        }
    }
    val topProducts = productTotals.entries
        .map { Triple(it.key, it.value.first, it.value.second) }
        .sortedByDescending { it.third }
        .take(5)

    // Always build last 7 calendar days for the trend chart
    val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
    val trend = (6 downTo 0).map { daysAgo ->
        val startCal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStart = startCal.timeInMillis
        val dayEnd = dayStart + 86_400_000L
        val daySales = invoices
            .filter { it.createdAt in dayStart until dayEnd }
            .sumOf { it.grandTotal }
            .roundMoney()
        val dayExp = expenses
            .filter { it.dateMillis in dayStart until dayEnd }
            .sumOf { it.amount }
            .roundMoney()
        DailyTrendPoint(
            label = dayFmt.format(Date(dayStart)),
            sales = daySales,
            expenses = dayExp,
        )
    }

    return ReportSummary(
        rangeLabel = range.label,
        invoiceCount = filteredInvoices.size,
        totalSales = totalSales,
        totalCollected = totalCollected,
        totalPendingDues = totalPendingDues,
        totalExpenses = totalExpenses,
        netCashFlow = netCashFlow,
        netProfitEstimate = netProfitEstimate,
        stockCostValue = products.sumOf { it.costValue }.roundMoney(),
        stockRetailValue = products.sumOf { it.stockValue }.roundMoney(),
        lowStockCount = products.count { it.lowStockAlert },
        customerDuesTotal = customers.sumOf { it.dueBalance }.roundMoney(),
        paymentBreakdown = paymentBreakdown,
        expenseBreakdown = expenseBreakdown,
        topProducts = topProducts,
        dailyTrend = trend,
    )
}
