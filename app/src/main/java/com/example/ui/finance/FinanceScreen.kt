package com.example.ui.finance

import com.example.ui.theme.cardBorder
import com.example.ui.components.WebDropdownField
import com.example.ui.components.WebOption
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.money.Money
import com.example.core.time.DhakaTime
import com.example.data.model.DepartmentRecord
import com.example.data.model.EmployeeAdvance
import com.example.data.model.EmployeeLoan
import com.example.data.model.PaymentSlip
import com.example.data.model.RentItem
import com.example.data.model.RentItemUpsertRequest
import com.example.data.model.RentPayment
import com.example.data.model.SalaryPayment
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    state: FinanceUiState,
    isAdmin: Boolean,
    canEdit: Boolean,
    isOnline: Boolean,
    onSelectTab: (FinanceTab) -> Unit,
    onRefresh: () -> Unit,
    onStepSalaryMonth: (Int) -> Unit,
    onStepRentMonth: (Int) -> Unit,
    onLoanFilterChange: (LoanStatusFilter) -> Unit,
    onLoanSearchChange: (String) -> Unit,
    onRentCategoryChange: (RentCategoryFilter) -> Unit,
    onRentStatusChange: (RentPaymentStatusFilter) -> Unit,
    onRentSearchChange: (String) -> Unit,
    onOpenPaymentSlip: (String) -> Unit,
    onDismissPaymentSlip: () -> Unit,
    onOpenTransactionId: (String) -> Unit,
    onSaveRentItem: (editingId: String?, req: RentItemUpsertRequest, onDone: () -> Unit) -> Unit,
    onDeleteRentItem: (String) -> Unit,
    onOpenEntryWizard: () -> Unit,
) {
    var editingRentItem by remember { mutableStateOf<RentItem?>(null) }
    var showAddRentItem by remember { mutableStateOf(false) }
    var pendingDeleteRentItem by remember { mutableStateOf<RentItem?>(null) }

    Scaffold(
        floatingActionButton = {
            if (canEdit && isOnline) {
                val addingRentItem = state.selectedTab == FinanceTab.RENT && isAdmin
                FloatingActionButton(

                            onClick = {
                        if (addingRentItem) showAddRentItem = true else onOpenEntryWizard()
                    },
                    modifier = Modifier.testTag("finance_add_fab"),
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = if (addingRentItem) "Add rent item" else "New entry",
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Finance",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "Payroll, staff loans and rent",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("finance_refresh_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh finance")
                }
            }

            PrimaryTabRow(selectedTabIndex = state.selectedTab.ordinal) {
                FinanceTab.entries.forEach { tab ->
                    Tab(
                        selected = state.selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        text = { Text(tab.label, maxLines = 1) },
                        modifier = Modifier.testTag("finance_tab_${tab.name.lowercase()}"),
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    state.error?.let { err ->
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    err,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    state.message?.let { msg ->
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    msg,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    if (state.loading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    } else {
                        when (state.selectedTab) {
                            FinanceTab.SALARY_ADVANCES -> {
                                item {
                                    MonthStepperCard(
                                        monthKey = state.salaryMonthKey,
                                        onPrev = { onStepSalaryMonth(-1) },
                                        onNext = { onStepSalaryMonth(1) },
                                        totalPaisa = state.salaries.sumOf { it.netPaidPaisa },
                                        countLabel = "${state.salaries.size} salary payments",
                                        testTagPrefix = "salary",
                                    )
                                }

                                if (state.salaries.isEmpty()) {
                                    item {
                                        EmptySectionCard("No salary payments recorded for ${DhakaTime.formatMonthLabel(state.salaryMonthKey)}.")
                                    }
                                } else {
                                    items(state.salaries, key = { "sal_${it.id}" }) { payment ->
                                        SalaryPaymentCard(
                                            payment = payment,
                                            onOpenSlip = { onOpenPaymentSlip(payment.id) },
                                            onOpenTx = payment.linkedTxId?.let { txId -> { onOpenTransactionId(txId) } },
                                        )
                                    }
                                }

                                item {
                                    Text(
                                        text = "Salary Advances (${state.advances.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                                if (state.advances.isEmpty()) {
                                    item { EmptySectionCard("No salary advances recorded.") }
                                } else {
                                    items(state.advances, key = { "adv_${it.id}" }) { adv ->
                                        AdvanceCard(
                                            advance = adv,
                                            onOpenTx = adv.linkedTxId.takeIf { it.isNotBlank() }?.let { txId ->
                                                { onOpenTransactionId(txId) }
                                            },
                                        )
                                    }
                                }
                            }

                            FinanceTab.LOANS -> {
                                item {
                                    val activeLoans = state.loans.filter { it.status == "active" }
                                    LoanOverviewCard(
                                        activeCount = activeLoans.size,
                                        settledCount = state.loans.count { it.status == "settled" },
                                        outstandingPaisa = activeLoans.sumOf { it.remainingPaisa },
                                    )
                                }
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                                            value = state.loanSearch,
                                            onValueChange = onLoanSearchChange,
                                            placeholder = { Text("Search loan #, staff, purpose…") },
                                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                            trailingIcon = {
                                                if (state.loanSearch.isNotEmpty()) {
                                                    IconButton(onClick = { onLoanSearchChange("") }) {
                                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                                    }
                                                }
                                            },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("loans_search_input"),
                                        )
                                        WebDropdownField(
                                            value = state.loanFilter.name,
                                            options = LoanStatusFilter.entries.map { WebOption(it.name, when (it) { LoanStatusFilter.ALL -> "All Loans"; LoanStatusFilter.ACTIVE -> "Active Only"; LoanStatusFilter.SETTLED -> "Settled" }) },
                                            onValueChange = { value -> LoanStatusFilter.entries.firstOrNull { it.name == value }?.let(onLoanFilterChange) },
                                            placeholder = "All Loans",
                                            label = "Loan status",
                                            modifier = Modifier.fillMaxWidth(),
                                            searchable = false,
                                            testTag = "loan_filter_select",
                                        )
                                    }
                                }

                                val loans = state.filteredLoans
                                if (loans.isEmpty()) {
                                    item { EmptySectionCard("No matching employee loans found.") }
                                } else {
                                    items(loans, key = { "loan_${it.id}" }) { loan ->
                                        LoanCard(
                                            loan = loan,
                                            onOpenTx = onOpenTransactionId,
                                        )
                                    }
                                }
                            }

                            FinanceTab.RENT -> {
                                item {
                                    MonthStepperCard(
                                        monthKey = state.rentMonthKey,
                                        onPrev = { onStepRentMonth(-1) },
                                        onNext = { onStepRentMonth(1) },
                                        totalPaisa = state.rentPayments.sumOf { it.amountPaisa },
                                        countLabel = "${state.rentPayments.size} rent payments",
                                        testTagPrefix = "rent",
                                    )
                                }

                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                                            value = state.rentSearch,
                                            onValueChange = onRentSearchChange,
                                            placeholder = { Text("Search rent items…") },
                                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                            trailingIcon = {
                                                if (state.rentSearch.isNotEmpty()) {
                                                    IconButton(onClick = { onRentSearchChange("") }) {
                                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                                    }
                                                }
                                            },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("rent_search_input"),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            WebDropdownField(
                                                value = state.rentCategoryFilter.name,
                                                options = RentCategoryFilter.entries.map { WebOption(it.name, it.label) },
                                                onValueChange = { value -> RentCategoryFilter.entries.firstOrNull { it.name == value }?.let(onRentCategoryChange) },
                                                placeholder = "All Categories",
                                                label = "Category",
                                                modifier = Modifier.weight(1f),
                                                searchable = false,
                                                testTag = "rent_category_filter",
                                            )
                                            WebDropdownField(
                                                value = state.rentStatusFilter.name,
                                                options = RentPaymentStatusFilter.entries.map { WebOption(it.name, it.label) },
                                                onValueChange = { value -> RentPaymentStatusFilter.entries.firstOrNull { it.name == value }?.let(onRentStatusChange) },
                                                placeholder = "All Statuses",
                                                label = "Payment status",
                                                modifier = Modifier.weight(1f),
                                                searchable = false,
                                                testTag = "rent_status_filter",
                                            )
                                        }
                                    }
                                }

                                item {
                                    Text("Rent Schedule (${state.filteredRentItems.size})", style = MaterialTheme.typography.titleMedium)
                                }
                                if (state.filteredRentItems.isEmpty()) {
                                    item { EmptySectionCard("No rent items match this filter.") }
                                } else {
                                    items(state.filteredRentItems, key = { "ri_${it.id}" }) { rentItem ->
                                        val paidForItem = state.rentPayments
                                            .filter { it.rentItemId == rentItem.id }
                                            .sumOf { it.amountPaisa }
                                        RentItemCard(
                                            item = rentItem,
                                            paidThisMonthPaisa = paidForItem,
                                            isAdmin = isAdmin && isOnline,
                                            onEdit = { editingRentItem = rentItem },
                                            onDelete = { pendingDeleteRentItem = rentItem },
                                        )
                                    }
                                }

                                item {
                                    Text(
                                        "Rent Payments · ${DhakaTime.formatMonthLabel(state.rentMonthKey)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                                if (state.rentPayments.isEmpty()) {
                                    item { EmptySectionCard("No rent payments recorded for this month.") }
                                } else {
                                    items(state.rentPayments, key = { "rp_${it.id}" }) { rp ->
                                        RentPaymentCard(
                                            payment = rp,
                                            onOpenTx = rp.linkedTxId?.let { txId -> { onOpenTransactionId(txId) } },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(64.dp)) }
                }
            }
        }
    }

    if (state.slipLoading || state.activeSlip != null || state.slipError != null) {
        PaymentSlipDialog(
            loading = state.slipLoading,
            slip = state.activeSlip,
            error = state.slipError,
            onDismiss = onDismissPaymentSlip,
        )
    }

    if (showAddRentItem || editingRentItem != null) {
        RentItemFormDialog(
            initial = editingRentItem,
            departments = state.departments.filter { it.active && it.division != "ict" },
            saving = state.rentItemBusy,
            onDismiss = {
                showAddRentItem = false
                editingRentItem = null
            },
            onSubmit = { req ->
                val targetId = editingRentItem?.id
                onSaveRentItem(targetId, req) {
                    showAddRentItem = false
                    editingRentItem = null
                }
            },
        )
    }

    if (pendingDeleteRentItem != null) {
        val target = pendingDeleteRentItem!!
        AlertDialog(
            onDismissRequest = { pendingDeleteRentItem = null },
            title = { Text("Delete Rent Item") },
            text = { Text("Delete \"${target.name}\"? Existing rent payment history stays intact.") },
            confirmButton = {
                Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                    onClick = {
                        pendingDeleteRentItem = null
                        onDeleteRentItem(target.id)
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRentItem = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun LoanOverviewCard(
    activeCount: Int,
    settledCount: Int,
    outstandingPaisa: Long,
) {
    Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),
        border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "Outstanding loan balance",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                Money.formatBDT(outstandingPaisa),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("$activeCount active", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$settledCount settled", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MonthStepperCard(
    monthKey: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    totalPaisa: Long,
    countLabel: String,
    testTagPrefix: String,
) {
    Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrev, modifier = Modifier.testTag("${testTagPrefix}_prev_month")) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    DhakaTime.formatMonthLabel(monthKey),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    Money.formatBDT(totalPaisa),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    countLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.testTag("${testTagPrefix}_next_month")) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
            }
        }
    }
}

@Composable
private fun SalaryPaymentCard(
    payment: SalaryPayment,
    onOpenSlip: () -> Unit,
    onOpenTx: (() -> Unit)?,
) {
    Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("salary_card_${payment.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(payment.employeeName, style = MaterialTheme.typography.titleSmall)
                Text(
                    Money.formatBDT(payment.netPaidPaisa),
                    style = MonoAmountStyle.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            Text(
                listOfNotNull(
                    DhakaTime.formatShortDate(payment.paidDate),
                    payment.paymentMethod.takeIf { it.isNotBlank() },
                    payment.department.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val deductions = payment.loanDeductionPaisa + payment.advanceDeductionPaisa + payment.otherDeductionPaisa
            if (deductions > 0L || payment.bonusPaisa > 0L) {
                Text(
                    "Base ${Money.formatBDT(payment.baseSalaryPaisa)}" +
                        (if (payment.bonusPaisa > 0L) " + Bonus ${Money.formatBDT(payment.bonusPaisa)}" else "") +
                        (if (deductions > 0L) " − Ded ${Money.formatBDT(deductions)}" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenSlip,
                    modifier = Modifier.testTag("open_slip_${payment.id}"),
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(payment.slipNo ?: "Payment Slip")
                }
                if (onOpenTx != null) {
                    TextButton(onClick = onOpenTx) {
                        @Suppress("DEPRECATION")
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(payment.linkedVoucherNo ?: "Voucher")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdvanceCard(
    advance: EmployeeAdvance,
    onOpenTx: (() -> Unit)?,
) {
    val financeColors = LocalFinanceColors.current
    Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("advance_card_${advance.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${advance.employeeName} · ${advance.advanceNo}", style = MaterialTheme.typography.titleSmall)
                Surface(
                    color = if (advance.status == "active") financeColors.warningContainer else financeColors.incomeContainer,
                    shape = MaterialTheme.shapes.extraSmall,
                ) {
                    Text(
                        advance.status.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                "Month ${DhakaTime.formatMonthLabel(advance.monthKey)} · Issued ${DhakaTime.formatShortDate(advance.issuedDate)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Principal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Money.formatBDT(advance.principalPaisa), style = MonoAmountStyle.copy(fontWeight = FontWeight.Medium))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Remaining", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Money.formatBDT(advance.remainingPaisa),
                        style = MonoAmountStyle.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
            if (advance.repayments.isNotEmpty()) {
                Text(
                    "${advance.repayments.size} repayment(s) recorded",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onOpenTx != null) {
                TextButton(onClick = onOpenTx) {
                    Text("View Voucher ${advance.linkedVoucherNo}")
                }
            }
        }
    }
}

@Composable
private fun LoanCard(
    loan: EmployeeLoan,
    onOpenTx: (String) -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    var expanded by remember { mutableStateOf(false) }

    Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("loan_card_${loan.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${loan.employeeName} · ${loan.loanNo}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${DhakaTime.formatShortDate(loan.issuedDate)} · ${loan.purpose.ifBlank { loan.head }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = if (loan.status == "active") financeColors.warningContainer else financeColors.incomeContainer,
                        shape = MaterialTheme.shapes.extraSmall,
                    ) {
                        Text(
                            loan.status.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Icon(
                        if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Principal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Money.formatBDT(loan.principalPaisa), style = MonoAmountStyle.copy(fontWeight = FontWeight.Medium))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Remaining", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Money.formatBDT(loan.remainingPaisa),
                        style = MonoAmountStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = if (loan.remainingPaisa > 0L) financeColors.warning else financeColors.income,
                    )
                }
            }

            if (expanded) {
                HorizontalDivider()
                if (!loan.linkedTxId.isNullOrBlank()) {
                    TextButton(onClick = { onOpenTx(loan.linkedTxId) }) {
                        Text("Open Issue Voucher ${loan.linkedVoucherNo.orEmpty()}")
                    }
                }
                if (loan.repayments.isEmpty()) {
                    Text(
                        "No repayments recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text("Repayments (${loan.repayments.size})", style = MaterialTheme.typography.labelMedium)
                    loan.repayments.forEach { rp ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "${DhakaTime.formatShortDate(rp.paidDate)} · ${rp.paymentMethod} (${rp.source})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                Money.formatBDT(rp.amountPaisa),
                                style = MonoAmountStyle,
                                color = financeColors.income,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RentItemCard(
    item: RentItem,
    paidThisMonthPaisa: Long,
    isAdmin: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheduled = item.monthlyAmountPaisa + item.urgentAmountPaisa
    val remaining = (scheduled - paidThisMonthPaisa).coerceAtLeast(0L)
    val financeColors = LocalFinanceColors.current

    Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rent_item_${item.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        listOfNotNull(
                            item.department.takeIf { it.isNotBlank() },
                            if (item.category == "urgent") "Urgent / Ad-hoc" else "Regular Monthly",
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isAdmin) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_rent_${item.id}")) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit rent item")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_rent_${item.id}")) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete rent item",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Scheduled: ${Money.formatBDT(scheduled)}", style = MaterialTheme.typography.bodySmall)
                Text(
                    text = if (remaining == 0L && scheduled > 0L) "Paid" else "Due ${Money.formatBDT(remaining)}",
                    style = MonoAmountStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = if (remaining == 0L && scheduled > 0L) financeColors.income else financeColors.warning,
                )
            }
        }
    }
}

@Composable
private fun RentPaymentCard(
    payment: RentPayment,
    onOpenTx: (() -> Unit)?,
) {
    Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rent_payment_${payment.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(payment.rentItemName, style = MaterialTheme.typography.titleSmall)
                Text(
                    "${DhakaTime.formatShortDate(payment.paidDate)} · ${payment.paymentMethod}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (onOpenTx != null) {
                    TextButton(onClick = onOpenTx) {
                        Text("Voucher ${payment.linkedVoucherNo.orEmpty()}")
                    }
                }
            }
            Text(Money.formatBDT(payment.amountPaisa), style = MonoAmountStyle.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}

@Composable
private fun PaymentSlipDialog(
    loading: Boolean,
    slip: PaymentSlip?,
    error: String?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (slip != null) "Payment Slip · ${slip.slipNo}" else "Payment Slip")
        },
        text = {
            when {
                loading -> Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                slip != null -> {
                    val d = slip.data
                    val gross = d.baseSalaryPaisa + d.bonusPaisa
                    val totalDed = d.loanDeductionPaisa + d.advanceDeductionPaisa + d.otherDeductionPaisa
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (slip.status == "void") {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    "VOIDED · ${slip.voidReason}",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }
                        SlipRow("Employee", "${d.employee.name} (${d.employee.code})")
                        SlipRow("Department", d.department.ifBlank { d.employee.department })
                        SlipRow("Month", DhakaTime.formatMonthLabel(d.monthKey))
                        SlipRow("Paid Date", DhakaTime.formatShortDate(d.paidDate))
                        SlipRow("Installment #", d.installmentNo.toString())
                        SlipRow("Voucher #", d.voucherNo)
                        HorizontalDivider()
                        SlipRow("Base Salary", Money.formatBDT(d.baseSalaryPaisa))
                        if (d.bonusPaisa > 0L) SlipRow("Bonus", Money.formatBDT(d.bonusPaisa))
                        SlipRow("Gross", Money.formatBDT(gross))
                        if (d.loanDeductionPaisa > 0L) SlipRow("Loan Deduction", Money.formatBDT(d.loanDeductionPaisa))
                        if (d.advanceDeductionPaisa > 0L) SlipRow("Advance Deduction", Money.formatBDT(d.advanceDeductionPaisa))
                        if (d.otherDeductionPaisa > 0L) SlipRow("Other Deduction", Money.formatBDT(d.otherDeductionPaisa))
                        SlipRow("Total Deductions", Money.formatBDT(totalDed))
                        HorizontalDivider()
                        SlipRow("NET PAID", Money.formatBDT(d.netPaidPaisa))
                        SlipRow("Month Paid to Date", Money.formatBDT(d.monthPaidToDatePaisa))
                        SlipRow("Remaining Month Balance", Money.formatBDT(d.balanceAfterPaisa))
                        if (d.notes.isNotBlank()) SlipRow("Notes", d.notes)
                        Text(
                            "Income & Expense · Rev ${slip.revision} · ${slip.contentSha.take(8)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun SlipRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoAmountStyle)
    }
}

@Composable
private fun RentItemFormDialog(
    initial: RentItem?,
    departments: List<DepartmentRecord>,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (RentItemUpsertRequest) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "regular") }
    var monthlyAmount by remember {
        mutableStateOf(
            if (initial != null && initial.monthlyAmountPaisa > 0L) {
                Money.fromPaisa(initial.monthlyAmountPaisa)
            } else "",
        )
    }
    var urgentAmount by remember {
        mutableStateOf(
            if (initial != null && initial.urgentAmountPaisa > 0L) {
                Money.fromPaisa(initial.urgentAmountPaisa)
            } else "",
        )
    }
    var department by remember {
        mutableStateOf(initial?.department?.ifBlank { departments.firstOrNull()?.name.orEmpty() } ?: departments.firstOrNull()?.name.orEmpty())
    }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Rent Item" else "Edit Rent Item") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Rent Item Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rent_form_name"),
                )
                WebDropdownField(
                    value = category,
                    options = listOf(WebOption("regular", "Regular Monthly Rent"), WebOption("urgent", "Urgent / Ad-hoc Rent")),
                    onValueChange = { category = it },
                    placeholder = "Select rent category",
                    label = "Category *",
                    modifier = Modifier.fillMaxWidth(),
                    searchable = false,
                    testTag = "rent_form_category",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                        value = monthlyAmount,
                        onValueChange = { monthlyAmount = it },
                        label = { Text("Monthly (BDT)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("rent_form_monthly"),
                    )
                    OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                        value = urgentAmount,
                        onValueChange = { urgentAmount = it },
                        label = { Text("Urgent (BDT)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (departments.isNotEmpty()) {
                    WebDropdownField(
                        value = department,
                        options = departments.map { WebOption(it.name, it.name) },
                        onValueChange = { department = it },
                        placeholder = "Select department",
                        label = "Department *",
                        modifier = Modifier.fillMaxWidth(),
                        searchable = departments.size > 8,
                        testTag = "rent_form_department",
                    )
                } else {
                    OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                        value = department,
                        onValueChange = { department = it },
                        label = { Text("Department") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (initial != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Active", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
                if (localError != null) {
                    Text(localError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                enabled = !saving,
                onClick = {
                    if (name.trim().length < 2) {
                        localError = "Name is required."
                        return@Button
                    }
                    val monthlyPaisa = if (monthlyAmount.isBlank()) 0L else Money.toPaisa(monthlyAmount)
                    val urgentPaisa = if (urgentAmount.isBlank()) 0L else Money.toPaisa(urgentAmount)
                    if (monthlyPaisa == null || urgentPaisa == null || (monthlyPaisa <= 0L && urgentPaisa <= 0L)) {
                        localError = "Enter a monthly or urgent amount greater than ৳0.00."
                        return@Button
                    }
                    localError = null
                    onSubmit(
                        RentItemUpsertRequest(
                            name = name.trim(),
                            category = category,
                            monthlyAmountPaisa = monthlyPaisa,
                            urgentAmountPaisa = urgentPaisa,
                            department = department.trim(),
                            notes = notes.trim().takeIf { it.isNotEmpty() },
                            active = active,
                        ),
                    )
                },
                modifier = Modifier.testTag("rent_form_submit"),
            ) {
                Text(if (saving) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun EmptySectionCard(message: String) {
    Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
}
