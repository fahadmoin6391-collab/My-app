package com.example.ui.expenses

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.security.AccessRole
import com.example.data.model.BusinessProfile
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.PaymentMethod
import com.example.data.model.SalaryPayment
import com.example.data.model.StaffMember
import com.example.data.model.UiState
import com.example.data.model.formatMoney
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.SearchFilterField
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import java.util.Calendar
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesStaffScreen(
    expensesState: UiState<List<Expense>>,
    staffState: UiState<List<StaffMember>>,
    salaryPaymentsState: UiState<List<SalaryPayment>>,
    profile: BusinessProfile?,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onSaveExpense: (
        existingId: String?,
        title: String,
        category: ExpenseCategory,
        amount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        onDone: () -> Unit,
    ) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onSaveStaffMember: (
        existingId: String?,
        name: String,
        role: String,
        phone: String,
        monthlySalary: Double,
        active: Boolean,
        notes: String,
        onDone: () -> Unit,
    ) -> Unit,
    onRecordSalaryPayment: (
        staff: StaffMember,
        amount: Double,
        paymentMethod: PaymentMethod,
        paymentType: String,
        notes: String,
        logAsExpense: Boolean,
        onDone: () -> Unit,
    ) -> Unit,
    onStartNewMonth: (StaffMember) -> Unit,
    onDeleteStaffMember: (StaffMember) -> Unit,
    onUpdateStaffPinAndRole: (staffId: String, role: AccessRole, newPin: String?, onDone: () -> Unit) -> Unit = { _, _, _, done -> done() },
) {
    BackHandler(onBack = onNavigateBack)

    val currency = profile?.currencySymbol ?: "₹"
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Expenses, 1 = Staff

    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var showExpenseEditor by remember { mutableStateOf(false) }
    var deleteExpenseTarget by remember { mutableStateOf<Expense?>(null) }

    var editingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var showStaffEditor by remember { mutableStateOf(false) }
    var paySalaryTarget by remember { mutableStateOf<StaffMember?>(null) }
    var historyStaffTarget by remember { mutableStateOf<StaffMember?>(null) }
    var newMonthTarget by remember { mutableStateOf<StaffMember?>(null) }
    var deleteStaffTarget by remember { mutableStateOf<StaffMember?>(null) }
    var rolePinStaffTarget by remember { mutableStateOf<StaffMember?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Expenses & Staff",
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
                            .testTag("expenses_staff_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (selectedTab == 0) {
                        editingExpense = null
                        showExpenseEditor = true
                    } else {
                        editingStaff = null
                        showStaffEditor = true
                    }
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(if (selectedTab == 0) "Add Expense" else "Add Staff") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag(
                    if (selectedTab == 0) "add_expense_fab" else "add_staff_fab"
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Expenses") },
                    icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("tab_expenses"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Staff & Salary") },
                    icon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("tab_staff"),
                )
            }

            if (selectedTab == 0) {
                ExpensesTabContent(
                    expensesState = expensesState,
                    currency = currency,
                    onAddExpense = {
                        editingExpense = null
                        showExpenseEditor = true
                    },
                    onEditExpense = { exp ->
                        editingExpense = exp
                        showExpenseEditor = true
                    },
                    onDeleteExpense = { exp -> deleteExpenseTarget = exp },
                )
            } else {
                val allPayments = (salaryPaymentsState as? UiState.Success)?.data.orEmpty()
                StaffTabContent(
                    staffState = staffState,
                    salaryPayments = allPayments,
                    currency = currency,
                    onAddStaff = {
                        editingStaff = null
                        showStaffEditor = true
                    },
                    onEditStaff = { member ->
                        editingStaff = member
                        showStaffEditor = true
                    },
                    onPaySalary = { member -> paySalaryTarget = member },
                    onViewHistory = { member -> historyStaffTarget = member },
                    onStartNewMonth = { member -> newMonthTarget = member },
                    onManagePin = { member -> rolePinStaffTarget = member },
                    onDeleteStaff = { member -> deleteStaffTarget = member },
                )
            }
        }
    }

    if (showExpenseEditor) {
        ModalBottomSheet(
            onDismissRequest = { showExpenseEditor = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            ExpenseEditorSheet(
                existing = editingExpense,
                currency = currency,
                onSave = { title, category, amount, method, notes ->
                    onSaveExpense(
                        editingExpense?.id,
                        title,
                        category,
                        amount,
                        method,
                        notes,
                    ) { showExpenseEditor = false }
                },
            )
        }
    }

    if (showStaffEditor) {
        ModalBottomSheet(
            onDismissRequest = { showStaffEditor = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            StaffEditorSheet(
                existing = editingStaff,
                currency = currency,
                onSave = { name, role, phone, salary, active, notes ->
                    onSaveStaffMember(
                        editingStaff?.id,
                        name,
                        role,
                        phone,
                        salary,
                        active,
                        notes,
                    ) { showStaffEditor = false }
                },
            )
        }
    }

    paySalaryTarget?.let { member ->
        ModalBottomSheet(
            onDismissRequest = { paySalaryTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            PaySalarySheet(
                staff = member,
                currency = currency,
                onConfirm = { amount, method, type, notes, logAsExpense ->
                    onRecordSalaryPayment(
                        member,
                        amount,
                        method,
                        type,
                        notes,
                        logAsExpense,
                    ) { paySalaryTarget = null }
                },
            )
        }
    }

    historyStaffTarget?.let { member ->
        val payments = (salaryPaymentsState as? UiState.Success)?.data.orEmpty()
            .filter { it.staffId == member.id }
        ModalBottomSheet(
            onDismissRequest = { historyStaffTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            StaffPaymentHistorySheet(
                staff = member,
                payments = payments,
                currency = currency,
            )
        }
    }

    deleteExpenseTarget?.let { exp ->
        ConfirmDeleteDialog(
            title = "Delete expense?",
            message = "Remove \"${exp.title}\" (${formatMoney(exp.amount, currency)}) from your expense records?",
            onConfirm = {
                onDeleteExpense(exp)
                deleteExpenseTarget = null
            },
            onDismiss = { deleteExpenseTarget = null },
        )
    }

    newMonthTarget?.let { member ->
        val carryForward = if (member.isOverpaid) abs(member.balance) else 0.0
        AlertDialog(
            onDismissRequest = { newMonthTarget = null },
            title = { Text("Start New Month?") },
            text = {
                Text(
                    text = if (carryForward > 0.009) {
                        "${member.name} has taken an extra advance of ${formatMoney(carryForward, currency)} beyond their monthly salary. Starting a new month will reset Salary Paid to ${formatMoney(0.0, currency)} and carry forward ${formatMoney(carryForward, currency)} as Advance Taken."
                    } else {
                        "Reset ${member.name}'s monthly Salary Paid and Advance Taken to ${formatMoney(0.0, currency)} for the new month? Past payment history will remain saved."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onStartNewMonth(member)
                        newMonthTarget = null
                    },
                    modifier = Modifier.testTag("confirm_new_month_button"),
                ) {
                    Text("Start New Month")
                }
            },
            dismissButton = {
                TextButton(onClick = { newMonthTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    deleteStaffTarget?.let { member ->
        ConfirmDeleteDialog(
            title = "Remove staff member?",
            message = "Remove ${member.name} and their salary payment history? Logged expense entries will remain intact.",
            onConfirm = {
                onDeleteStaffMember(member)
                deleteStaffTarget = null
            },
            onDismiss = { deleteStaffTarget = null },
        )
    }

    rolePinStaffTarget?.let { member ->
        StaffRolePinDialog(
            member = member,
            onSave = { role, newPin ->
                onUpdateStaffPinAndRole(member.id, role, newPin) {
                    rolePinStaffTarget = null
                }
            },
            onDismiss = { rolePinStaffTarget = null },
        )
    }
}

@Composable
private fun ExpensesTabContent(
    expensesState: UiState<List<Expense>>,
    currency: String,
    onAddExpense: () -> Unit,
    onEditExpense: (Expense) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val startOfMonth = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    when (expensesState) {
        UiState.Loading -> Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { CircularProgressIndicator() }

        is UiState.Error -> EmptyStateView(
            title = "Could not load expenses",
            subtitle = expensesState.message,
        )

        is UiState.Success -> {
            val all = expensesState.data
            val totalSpent = remember(all) { all.sumOf { it.amount } }
            val monthSpent = remember(all, startOfMonth) {
                all.filter { it.dateMillis >= startOfMonth }.sumOf { it.amount }
            }
            val filtered = remember(all, searchQuery, selectedCategory) {
                all.filter { exp ->
                    val matchCat = selectedCategory == "All" || exp.parsedCategory.label == selectedCategory
                    val q = searchQuery.trim().lowercase()
                    val matchQ = q.isEmpty() ||
                        exp.title.lowercase().contains(q) ||
                        exp.parsedCategory.label.lowercase().contains(q) ||
                        exp.notes.lowercase().contains(q)
                    matchCat && matchQ
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricKpiCard(
                        label = "Total Spent",
                        value = formatMoney(totalSpent, currency),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    MetricKpiCard(
                        label = "This Month",
                        value = formatMoney(monthSpent, currency),
                        icon = Icons.Rounded.CalendarMonth,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    MetricKpiCard(
                        label = "Entries",
                        value = all.size.toString(),
                        icon = Icons.Rounded.ReceiptLong,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(0.7f),
                    )
                }

                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SearchFilterField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search expenses or notes",
                        testTag = "expenses_search_input",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = selectedCategory == "All",
                            onClick = { selectedCategory = "All" },
                            label = { Text("All") },
                        )
                        ExpenseCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat.label,
                                onClick = { selectedCategory = cat.label },
                                label = { Text(cat.label) },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (filtered.isEmpty()) {
                    EmptyStateView(
                        title = if (all.isEmpty()) "No expenses recorded" else "No matching expenses",
                        subtitle = if (all.isEmpty()) {
                            "Track rent, bills, supplies, transport, and staff salaries in one place."
                        } else {
                            "Try clearing the search or selecting a different category."
                        },
                        actionLabel = if (all.isEmpty()) "Add Expense" else null,
                        onAction = if (all.isEmpty()) onAddExpense else null,
                        actionTestTag = "empty_add_expense_button",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(filtered, key = { it.id }) { expense ->
                            ExpenseCard(
                                expense = expense,
                                currency = currency,
                                onEdit = { onEditExpense(expense) },
                                onDelete = { onDeleteExpense(expense) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseCard(
    expense: Expense,
    currency: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("expense_card_${expense.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = expense.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    StatusPill(
                        text = expense.parsedCategory.label,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Text(
                    text = "${expense.formattedDate} • ${expense.parsedPaymentMethod.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (expense.notes.isNotBlank()) {
                    Text(
                        text = expense.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatMoney(expense.amount, currency),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.error,
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ${expense.title}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StaffTabContent(
    staffState: UiState<List<StaffMember>>,
    salaryPayments: List<SalaryPayment>,
    currency: String,
    onAddStaff: () -> Unit,
    onEditStaff: (StaffMember) -> Unit,
    onPaySalary: (StaffMember) -> Unit,
    onViewHistory: (StaffMember) -> Unit,
    onStartNewMonth: (StaffMember) -> Unit,
    onManagePin: (StaffMember) -> Unit,
    onDeleteStaff: (StaffMember) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeOnly by remember { mutableStateOf(false) }

    when (staffState) {
        UiState.Loading -> Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { CircularProgressIndicator() }

        is UiState.Error -> EmptyStateView(
            title = "Could not load staff",
            subtitle = staffState.message,
        )

        is UiState.Success -> {
            val all = staffState.data
            val activeStaff = remember(all) { all.filter { it.active } }
            val monthlyPayroll = remember(activeStaff) { activeStaff.sumOf { it.monthlySalary } }
            val totalPaidAll = remember(all) { all.sumOf { it.totalPaid } }
            val filtered = remember(all, searchQuery, activeOnly) {
                all.filter { member ->
                    val matchStatus = !activeOnly || member.active
                    val q = searchQuery.trim().lowercase()
                    val matchQ = q.isEmpty() ||
                        member.name.lowercase().contains(q) ||
                        member.role.lowercase().contains(q) ||
                        member.phone.lowercase().contains(q)
                    matchStatus && matchQ
                }
            }
            val paymentCountByStaff = remember(salaryPayments) {
                salaryPayments.groupingBy { it.staffId }.eachCount()
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricKpiCard(
                        label = "Active Staff",
                        value = activeStaff.size.toString(),
                        icon = Icons.Rounded.Groups,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(0.75f),
                    )
                    MetricKpiCard(
                        label = "Monthly Pay",
                        value = formatMoney(monthlyPayroll, currency),
                        icon = Icons.Rounded.Badge,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    MetricKpiCard(
                        label = "Total Paid",
                        value = formatMoney(totalPaidAll, currency),
                        icon = Icons.Rounded.Payments,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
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
                        placeholder = "Search staff name, role, or phone",
                        testTag = "staff_search_input",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !activeOnly,
                            onClick = { activeOnly = false },
                            label = { Text("All (${all.size})") },
                        )
                        FilterChip(
                            selected = activeOnly,
                            onClick = { activeOnly = true },
                            label = { Text("Active (${activeStaff.size})") },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (filtered.isEmpty()) {
                    EmptyStateView(
                        title = if (all.isEmpty()) "No staff members yet" else "No matching staff",
                        subtitle = if (all.isEmpty()) {
                            "Add your shop team, track monthly salaries, and log salary or advance payments."
                        } else {
                            "Try clearing the search or filter."
                        },
                        actionLabel = if (all.isEmpty()) "Add Staff" else null,
                        onAction = if (all.isEmpty()) onAddStaff else null,
                        actionTestTag = "empty_add_staff_button",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(filtered, key = { it.id }) { member ->
                            StaffMemberCard(
                                member = member,
                                paymentCount = paymentCountByStaff[member.id] ?: 0,
                                currency = currency,
                                onEdit = { onEditStaff(member) },
                                onPaySalary = { onPaySalary(member) },
                                onViewHistory = { onViewHistory(member) },
                                onStartNewMonth = { onStartNewMonth(member) },
                                onManagePin = { onManagePin(member) },
                                onDelete = { onDeleteStaff(member) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffMemberCard(
    member: StaffMember,
    paymentCount: Int,
    currency: String,
    onEdit: () -> Unit,
    onPaySalary: () -> Unit,
    onViewHistory: () -> Unit,
    onStartNewMonth: () -> Unit,
    onManagePin: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("staff_card_${member.id}"),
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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        StatusPill(
                            text = if (member.active) "Active" else "Inactive",
                            containerColor = if (member.active) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (member.active) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    Text(
                        text = member.role,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (member.phone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = member.phone,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${formatMoney(member.monthlySalary, currency)}/mo",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Paid ${formatMoney(member.totalPaid, currency)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Monthly Salary / Advance / Balance breakdown
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Salary Paid",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatMoney(member.salaryPaid, currency),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Advance",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatMoney(member.advanceTaken, currency),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (member.advanceTaken > 0.009) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (member.isOverpaid) "Extra Adv." else "Balance",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (member.isOverpaid) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = formatMoney(abs(member.balance), currency),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = when {
                                member.isOverpaid -> MaterialTheme.colorScheme.error
                                member.balance > 0.009 -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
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
                    onClick = onPaySalary,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pay_salary_${member.id}"),
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pay Salary", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onStartNewMonth,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("new_month_${member.id}"),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Month", maxLines = 1)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onViewHistory,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("salary_history_${member.id}"),
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("History ($paymentCount)", maxLines = 1)
                    }
                    TextButton(
                        onClick = onManagePin,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("staff_role_pin_${member.id}"),
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (member.hasPin) "${AccessRole.fromRaw(member.accessRole).label} • PIN" else "Set PIN",
                            maxLines = 1,
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove ${member.name}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpenseEditorSheet(
    existing: Expense?,
    currency: String,
    onSave: (String, ExpenseCategory, Double, PaymentMethod, String) -> Unit,
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember { mutableStateOf(existing?.parsedCategory ?: ExpenseCategory.SUPPLIES) }
    var amountText by remember { mutableStateOf(existing?.let { String.format("%.2f", it.amount) }.orEmpty()) }
    var method by remember { mutableStateOf(existing?.parsedPaymentMethod ?: PaymentMethod.CASH) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (existing == null) "Add Expense" else "Edit Expense",
            style = MaterialTheme.typography.headlineSmall,
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it; errorMsg = null },
            label = { Text("Expense Title *") },
            placeholder = { Text("e.g., Shop Rent, Electricity Bill") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("expense_title_input"),
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it; errorMsg = null },
            label = { Text("Amount ($currency) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("expense_amount_input"),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpenseCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Payment Method",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(PaymentMethod.CASH, PaymentMethod.UPI, PaymentMethod.CARD).forEach { pm ->
                    FilterChip(
                        selected = method == pm,
                        onClick = { method = pm },
                        label = { Text(pm.label) },
                    )
                }
            }
        }
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        if (errorMsg != null) {
            Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                val amount = amountText.toDoubleOrNull() ?: 0.0
                when {
                    title.isBlank() -> errorMsg = "Enter an expense title."
                    amount <= 0.0 -> errorMsg = "Enter a valid amount greater than zero."
                    else -> onSave(title.trim(), category, amount, method, notes.trim())
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_expense_button"),
        ) {
            Text(if (existing == null) "Save Expense" else "Update Expense")
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun StaffEditorSheet(
    existing: StaffMember?,
    currency: String,
    onSave: (String, String, String, Double, Boolean, String) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var role by remember { mutableStateOf(existing?.role ?: "Sales Associate") }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var salaryText by remember {
        mutableStateOf(existing?.let { String.format("%.2f", it.monthlySalary) }.orEmpty())
    }
    var active by remember { mutableStateOf(existing?.active ?: true) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (existing == null) "Add Staff Member" else "Edit Staff Member",
            style = MaterialTheme.typography.headlineSmall,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; errorMsg = null },
            label = { Text("Full Name *") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("staff_name_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = role,
                onValueChange = { role = it },
                label = { Text("Role") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = salaryText,
            onValueChange = { salaryText = it; errorMsg = null },
            label = { Text("Monthly Salary ($currency)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("staff_salary_input"),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Active Employee", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Included in monthly payroll total",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = active, onCheckedChange = { active = it })
        }
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        if (errorMsg != null) {
            Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                val salary = salaryText.toDoubleOrNull() ?: 0.0
                when {
                    name.isBlank() -> errorMsg = "Enter the staff member's name."
                    salary < 0.0 -> errorMsg = "Monthly salary cannot be negative."
                    else -> onSave(name.trim(), role.trim(), phone.trim(), salary, active, notes.trim())
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_staff_button"),
        ) {
            Text(if (existing == null) "Save Staff Member" else "Update Staff Member")
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun PaySalarySheet(
    staff: StaffMember,
    currency: String,
    onConfirm: (Double, PaymentMethod, String, String, Boolean) -> Unit,
) {
    var amountText by remember {
        mutableStateOf(
            if (staff.monthlySalary > 0.0) String.format("%.2f", staff.monthlySalary) else ""
        )
    }
    var paymentType by remember { mutableStateOf("Salary") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var notes by remember { mutableStateOf("") }
    var logAsExpense by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Pay ${staff.name}",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = "${staff.role} • Monthly Salary: ${formatMoney(staff.monthlySalary, currency)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Salary", "Advance", "Bonus").forEach { type ->
                FilterChip(
                    selected = paymentType == type,
                    onClick = { paymentType = type },
                    label = { Text(type) },
                )
            }
        }
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it; errorMsg = null },
            label = { Text("Payment Amount ($currency) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("salary_payment_amount_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(PaymentMethod.CASH, PaymentMethod.UPI, PaymentMethod.CARD).forEach { pm ->
                FilterChip(
                    selected = method == pm,
                    onClick = { method = pm },
                    label = { Text(pm.label) },
                )
            }
        }
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Note (e.g., December Salary)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { logAsExpense = !logAsExpense },
        ) {
            Checkbox(checked = logAsExpense, onCheckedChange = { logAsExpense = it })
            Text(
                text = "Also record in Expenses (Salary category)",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (errorMsg != null) {
            Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                val amount = amountText.toDoubleOrNull() ?: 0.0
                if (amount <= 0.0) {
                    errorMsg = "Enter a valid amount greater than zero."
                } else {
                    onConfirm(amount, method, paymentType, notes.trim(), logAsExpense)
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("confirm_salary_payment_button"),
        ) {
            Text("Record Payment")
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun StaffPaymentHistorySheet(
    staff: StaffMember,
    payments: List<SalaryPayment>,
    currency: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = "${staff.name} — Payments",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = "Total paid: ${formatMoney(staff.totalPaid, currency)}",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (payments.isEmpty()) {
            Text(
                text = "No salary payments recorded yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(payments, key = { it.id }) { p ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${p.paymentType} • ${p.parsedPaymentMethod.label}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                )
                                Text(
                                    text = p.formattedDate,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (p.notes.isNotBlank()) {
                                    Text(
                                        text = p.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = formatMoney(p.amount, currency),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffRolePinDialog(
    member: StaffMember,
    onSave: (AccessRole, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedRole by remember(member.id) {
        mutableStateOf(
            if (member.accessRole == AccessRole.OWNER.name) AccessRole.OWNER else AccessRole.CASHIER
        )
    }
    var pinText by remember(member.id) { mutableStateOf("") }
    var clearPin by remember(member.id) { mutableStateOf(false) }
    var errorMsg by remember(member.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("App Access • ${member.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose what this staff member can access when unlocking the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(AccessRole.CASHIER, AccessRole.OWNER).forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role.label) },
                            modifier = Modifier.testTag("staff_role_chip_${role.name.lowercase()}"),
                        )
                    }
                }
                OutlinedTextField(
                    value = pinText,
                    onValueChange = { input ->
                        if (input.length <= 6 && input.all { it.isDigit() }) {
                            pinText = input
                            clearPin = false
                            errorMsg = null
                        }
                    },
                    label = {
                        Text(
                            if (member.hasPin && !clearPin) {
                                "New 4–6 digit PIN (leave blank to keep)"
                            } else {
                                "Optional 4–6 digit PIN"
                            }
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_pin_input"),
                )
                if (member.hasPin) {
                    TextButton(
                        onClick = {
                            clearPin = true
                            pinText = ""
                            errorMsg = null
                        },
                        modifier = Modifier.testTag("staff_clear_pin_button"),
                    ) {
                        Text(
                            text = if (clearPin) "PIN will be cleared on save" else "Clear existing PIN",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = pinText.trim()
                    when {
                        clearPin -> onSave(selectedRole, "")
                        trimmed.isEmpty() -> onSave(selectedRole, null)
                        trimmed.length !in 4..6 -> errorMsg = "PIN must be 4 to 6 digits."
                        else -> onSave(selectedRole, trimmed)
                    }
                },
                modifier = Modifier.testTag("save_staff_role_pin_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

