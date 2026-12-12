package com.example.ui.transactions

import com.example.ui.theme.cardBorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.money.Money
import com.example.core.time.DhakaTime
import com.example.data.model.LedgerTransaction
import com.example.data.repository.LedgerFilterParams
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountStyle
import java.io.OutputStream

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionsScreen(
    state: TransactionsUiState,
    canEdit: Boolean,
    onSearchChange: (String) -> Unit,
    onApplyFilter: ((LedgerFilterParams) -> LedgerFilterParams) -> Unit,
    onClearFilters: () -> Unit,
    onLoadNextPage: () -> Unit,
    onExportToStream: (format: String, label: String?, out: OutputStream) -> Unit,
    onOpenTransaction: (LedgerTransaction) -> Unit,
    onNewEntry: () -> Unit,
) {
    val context = LocalContext.current
    val financeColors = LocalFinanceColors.current
    val listState = rememberLazyListState()
    val tableScrollState = rememberScrollState()

    var showFilterSheet by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf("csv") }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        if (uri != null) {
            val out = context.contentResolver.openOutputStream(uri)
            if (out != null) {
                val label = if (!state.filter.from.isNullOrBlank() && !state.filter.to.isNullOrBlank()) {
                    "${state.filter.from}-${state.filter.to}"
                } else {
                    "All-Transactions"
                }
                onExportToStream(pendingExportFormat, label, out)
            }
        }
    }

    val shouldLoadMore by remember(state.hasMore, state.loadingMore, state.items.size) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            state.hasMore && !state.loadingMore && state.items.isNotEmpty() && lastVisible >= state.items.size - 5
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadNextPage()
    }

    Scaffold(
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(

                            onClick = onNewEntry,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("tx_new_entry_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New Entry")
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            // Search & toolbar
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        value = state.filter.search,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search voucher, party, purpose…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.filter.search.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tx_search_input"),
                    )
                    IconButton(
                        onClick = { showFilterSheet = true },
                        modifier = Modifier.size(48.dp).testTag("tx_filter_button"),
                    ) {
                        Icon(Icons.Rounded.FilterList, contentDescription = "Filters")
                    }
                    Box {
                        IconButton(
                            onClick = { showExportMenu = true },
                            enabled = !state.exporting,
                            modifier = Modifier.size(48.dp).testTag("tx_export_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = "Export")
                        }
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Export CSV") },
                                onClick = {
                                    showExportMenu = false
                                    pendingExportFormat = "csv"
                                    createDocumentLauncher.launch("IncomeExpense-${DhakaTime.today()}.csv")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Export Excel (.xlsx)") },
                                onClick = {
                                    showExportMenu = false
                                    pendingExportFormat = "xlsx"
                                    createDocumentLauncher.launch("IncomeExpense-${DhakaTime.today()}.xlsx")
                                },
                            )
                            if (!state.filter.from.isNullOrBlank() && !state.filter.to.isNullOrBlank()) {
                                DropdownMenuItem(
                                    text = { Text("Export Statement Workbook (.xlsx)") },
                                    onClick = {
                                        showExportMenu = false
                                        pendingExportFormat = "statement_xlsx"
                                        createDocumentLauncher.launch("Statement-${state.filter.from}-${state.filter.to}.xlsx")
                                    },
                                )
                            }
                        }
                    }
                }

                // Quick kind & clear chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("all" to "All", "income" to "Income", "expense" to "Expense").forEach { (k, label) ->
                        FilterChip(
                            selected = state.filter.kind == k,
                            onClick = { onApplyFilter { it.copy(kind = k) } },
                            label = { Text(label) },
                            modifier = Modifier.testTag("tx_kind_$k"),
                        )
                    }
                    FilterChip(
                        selected = state.filter.auditFilter == "flagged",
                        onClick = {
                            onApplyFilter {
                                it.copy(auditFilter = if (it.auditFilter == "flagged") "all" else "flagged")
                            }
                        },
                        label = { Text("Flagged") },
                        modifier = Modifier.testTag("tx_flagged_chip"),
                    )
                    if (state.filter != LedgerFilterParams()) {
                        TextButton(onClick = onClearFilters, modifier = Modifier.testTag("tx_clear_filters")) {
                            Text("Reset Filters")
                        }
                    }
                }

                // Summary Strip
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SummaryStat("Entries", state.totalCount.toString(), MaterialTheme.colorScheme.onSurface)
                        SummaryStat("Income", Money.formatBDT(state.incomePaisa, compact = true), financeColors.income)
                        SummaryStat("Expense", Money.formatBDT(state.expensePaisa, compact = true), financeColors.expense)
                        SummaryStat("Net", Money.formatBDT(state.netPaisa, showSign = true, compact = true), MaterialTheme.colorScheme.primary)
                    }
                }

                if (state.error != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = state.error,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                if (state.message != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }

            if (state.loading && state.items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (state.items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No matching transactions found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Spreadsheet-style column labels remain visible while the records scroll.
                    TransactionTableHeader(scrollState = tableScrollState)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        items(
                            items = state.items,
                            key = { it.id },
                        ) { tx ->
                            TransactionTableRow(
                                tx = tx,
                                scrollState = tableScrollState,
                                onClick = { onOpenTransaction(tx) },
                            )
                        }

                        if (state.hasMore) {
                            item(key = "load_more") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (state.loadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                    } else {
                                        OutlinedButton(onClick = onLoadNextPage) {
                                            Text("Load next records")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            FilterBottomSheetContent(
                state = state,
                onApply = { params ->
                    showFilterSheet = false
                    onApplyFilter { params }
                },
                onReset = {
                    showFilterSheet = false
                    onClearFilters()
                },
            )
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
            color = color,
        )
    }
}

@Composable
private fun TransactionTableHeader(scrollState: androidx.compose.foundation.ScrollState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TableCell("DATE", 92.dp, header = true)
        TableCell("VOUCHER", 112.dp, header = true)
        TableCell("TYPE", 82.dp, header = true)
        TableCell("CATEGORY / PURPOSE", 190.dp, header = true)
        TableCell("PARTY", 150.dp, header = true)
        TableCell("DEPARTMENT", 130.dp, header = true)
        TableCell("PAYMENT", 120.dp, header = true)
        TableCell("FUND SOURCE", 140.dp, header = true)
        TableCell("AMOUNT (৳)", 132.dp, header = true, alignEnd = true)
        TableCell("STATUS", 100.dp, header = true)
    }
}

@Composable
private fun TransactionTableRow(
    tx: LedgerTransaction,
    scrollState: androidx.compose.foundation.ScrollState,
    onClick: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    val isIncome = tx.kind == "income"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .testTag("tx_row_${tx.id}")
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TableCell(DhakaTime.formatShortDate(tx.txDate), 92.dp)
        TableCell(tx.voucherNo, 112.dp, mono = true)
        TableCell(if (isIncome) "INCOME" else "EXPENSE", 82.dp, tint = if (isIncome) financeColors.income else financeColors.expense)
        TableCell(listOf(tx.head, tx.subCategory, tx.purpose).filter { it.isNotBlank() }.distinct().joinToString(" · "), 190.dp)
        TableCell(tx.counterparty.ifBlank { "—" }, 150.dp)
        TableCell(tx.department.ifBlank { "—" }, 130.dp)
        TableCell(tx.paymentMethod.ifBlank { "—" }, 120.dp)
        TableCell(tx.fundSourceName?.takeIf { it.isNotBlank() } ?: "—", 140.dp)
        TableCell(
            (if (isIncome) "+" else "−") + Money.formatBDT(tx.amountPaisa),
            132.dp,
            mono = true,
            alignEnd = true,
            tint = if (isIncome) financeColors.income else financeColors.expense,
        )
        TableCell(
            when {
                tx.status == "flagged" -> "FLAGGED"
                tx.editCount > 0 -> "EDITED"
                !tx.receiptSha.isNullOrBlank() -> "RECEIPT"
                else -> "—"
            },
            100.dp,
            tint = if (tx.status == "flagged") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), thickness = 0.6.dp)
}

@Composable
private fun TableCell(
    value: String,
    cellWidth: androidx.compose.ui.unit.Dp,
    header: Boolean = false,
    mono: Boolean = false,
    alignEnd: Boolean = false,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Box(
        modifier = Modifier.width(cellWidth).padding(end = 12.dp),
        contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = when {
                header -> MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                mono -> MonoAmountStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize)
                else -> MaterialTheme.typography.bodySmall
            },
            color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else tint,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterBottomSheetContent(
    state: TransactionsUiState,
    onApply: (LedgerFilterParams) -> Unit,
    onReset: () -> Unit,
) {
    var draft by remember(state.filter) { mutableStateOf(state.filter) }
    val sortOptions = listOf(
        "newest" to "Newest first",
        "oldest" to "Oldest first",
        "amount_desc" to "Amount ↓",
        "amount_asc" to "Amount ↑",
        "party_asc" to "Party A–Z",
        "voucher_desc" to "Voucher ↓",
    )
    val auditOptions = listOf(
        "all" to "All",
        "edited" to "Edited",
        "amount_changed" to "Amount Changed",
        "flagged" to "Flagged",
        "receipt" to "Has Receipt",
        "unclassified_dept" to "Needs Dept",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Filter & Sort Transactions", style = MaterialTheme.typography.titleLarge)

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
                value = draft.from.orEmpty(),
                onValueChange = { draft = draft.copy(from = it.ifBlank { null }) },
                label = { Text("From (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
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
                value = draft.to.orEmpty(),
                onValueChange = { draft = draft.copy(to = it.ifBlank { null }) },
                label = { Text("To (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Text("Sort", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            sortOptions.forEach { (key, label) ->
                FilterChip(
                    selected = draft.sort == key,
                    onClick = { draft = draft.copy(sort = key) },
                    label = { Text(label) },
                )
            }
        }

        Text("Audit State", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            auditOptions.forEach { (key, label) ->
                FilterChip(
                    selected = draft.auditFilter == key,
                    onClick = { draft = draft.copy(auditFilter = key) },
                    label = { Text(label) },
                )
            }
        }

        if (state.metadata.departments.isNotEmpty()) {
            Text("Department", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.metadata.departments.filter { it.active }.forEach { dept ->
                    FilterChip(
                        selected = draft.department == dept.name,
                        onClick = {
                            draft = draft.copy(department = if (draft.department == dept.name) null else dept.name)
                        },
                        label = { Text(dept.name) },
                    )
                }
            }
        }

        if (state.metadata.fundSources.isNotEmpty()) {
            Text("Fund Source", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.metadata.fundSources.forEach { src ->
                    FilterChip(
                        selected = draft.fundSourceId == src.id,
                        onClick = {
                            draft = draft.copy(fundSourceId = if (draft.fundSourceId == src.id) null else src.id)
                        },
                        label = { Text(src.name) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier.weight(1f).height(48.dp),
            ) { Text("Reset") }
            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                onClick = { onApply(draft) },
                modifier = Modifier.weight(2f).height(48.dp).testTag("apply_filters_button"),
            ) { Text("Apply Filters") }
        }
        Spacer(Modifier.height(16.dp))
    }
}
