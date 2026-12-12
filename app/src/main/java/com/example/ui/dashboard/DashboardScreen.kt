package com.example.ui.dashboard

import com.example.ui.theme.cardBorder
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.money.Money
import com.example.core.time.DhakaTime
import com.example.data.model.FundSource
import com.example.data.model.HeadTotal
import com.example.data.model.LedgerTransaction
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountStyle

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    canEdit: Boolean,
    isOnline: Boolean,
    onSelectMode: (TimeframeMode) -> Unit,
    onStepPeriod: (Int) -> Unit,
    onSetCustomRange: (String, String) -> Unit,
    onRefresh: () -> Unit,
    onNewEntry: () -> Unit,
    onOpenTransaction: (LedgerTransaction) -> Unit,
    onViewAllTransactions: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    val range = remember(state.mode, state.anchorDate, state.anchorMonth, state.anchorYear, state.customFrom, state.customTo) {
        state.computedRange()
    }
    var showCustomRangeDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(
                    onClick = onNewEntry,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("dashboard_new_entry_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New Entry")
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Timeframe pills
            item(key = "timeframes") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimeframeMode.entries.forEach { m ->
                        FilterChip(
                            selected = state.mode == m,
                            onClick = {
                                if (m == TimeframeMode.CUSTOM) showCustomRangeDialog = true
                                else onSelectMode(m)
                            },
                            label = { Text(m.label) },
                            modifier = Modifier.testTag("dashboard_mode_${m.name.lowercase()}"),
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.size(48.dp).testTag("dashboard_refresh_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh dashboard")
                    }
                }
            }

            // Period navigator + lock badge
            item(key = "period_header") {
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
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (state.mode != TimeframeMode.CUSTOM) {
                            IconButton(
                                onClick = { onStepPeriod(-1) },
                                modifier = Modifier.size(48.dp).testTag("dashboard_prev_period"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous period")
                            }
                        } else {
                            Spacer(Modifier.width(12.dp))
                        }

                        Column(
                            modifier = Modifier.weight(1f).clickable(enabled = state.mode == TimeframeMode.CUSTOM) {
                                showCustomRangeDialog = true
                            },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = range.label,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (state.isCurrentRangeLocked) {
                                Spacer(Modifier.height(2.dp))
                                Surface(
                                    color = financeColors.warningContainer,
                                    shape = MaterialTheme.shapes.small,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = financeColors.warning,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = "Period Locked",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = financeColors.warning,
                                        )
                                    }
                                }
                            }
                        }

                        if (state.mode != TimeframeMode.CUSTOM) {
                            IconButton(
                                onClick = { onStepPeriod(1) },
                                modifier = Modifier.size(48.dp).testTag("dashboard_next_period"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next period")
                            }
                        } else {
                            TextButton(onClick = { showCustomRangeDialog = true }) {
                                Text("Change")
                            }
                        }
                    }
                }
            }

            if (state.error != null) {
                item(key = "error") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = state.error,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            if (state.loading && state.summary == null) {
                item(key = "loading") {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            val summary = state.summary
            if (summary != null) {
                // Hero Balance & Income/Expense KPIs
                item(key = "kpis") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Period Net",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    summary.cashInHandPaisa?.let { cash ->
                                        Text(
                                            text = "Cash in Hand: ${Money.formatBDT(cash)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = Money.formatBDT(summary.closingBalancePaisa, showSign = true),
                                    style = MonoAmountStyle.copy(
                                        fontSize = MaterialTheme.typography.headlineLarge.fontSize,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            KpiCard(
                                title = "Income (${summary.incomeCount})",
                                amount = Money.formatBDT(summary.periodIncomePaisa),
                                accent = financeColors.income,
                                container = financeColors.incomeContainer,
                                icon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = financeColors.income) },
                                modifier = Modifier.weight(1f),
                            )
                            KpiCard(
                                title = "Expense (${summary.expenseCount})",
                                amount = Money.formatBDT(summary.periodExpensePaisa),
                                accent = financeColors.expense,
                                container = financeColors.expenseContainer,
                                icon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = financeColors.expense) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Fund sources
                if (state.fundSources.isNotEmpty()) {
                    item(key = "funds") {
                        FundSourcesCard(sources = state.fundSources)
                    }
                }

                // Expense Breakdown Chart + Bars
                val expHeads = summary.expenseByHead.filter { it.totalPaisa > 0L }
                if (expHeads.isNotEmpty()) {
                    item(key = "expense_chart") {
                        HeadBreakdownCard(
                            title = "Expense by Category / Cost Center",
                            rows = expHeads,
                            totalPaisa = summary.periodExpensePaisa,
                            isIncome = false,
                        )
                    }
                }

                // Income Breakdown Chart + Bars
                val incHeads = summary.incomeByHead.filter { it.totalPaisa > 0L }
                if (incHeads.isNotEmpty()) {
                    item(key = "income_chart") {
                        HeadBreakdownCard(
                            title = "Income by Channel",
                            rows = incHeads,
                            totalPaisa = summary.periodIncomePaisa,
                            isIncome = true,
                        )
                    }
                }

                // Recent Transactions header
                item(key = "recent_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Recent Period Entries (${summary.periodTransactionCount})",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TextButton(
                            onClick = onViewAllTransactions,
                            modifier = Modifier.testTag("dashboard_view_all_tx"),
                        ) {
                            Text("View All")
                        }
                    }
                }

                if (summary.periodTransactions.isEmpty()) {
                    item(key = "no_recent") {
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
                                text = "No transactions recorded in this period.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(
                        items = summary.periodTransactions,
                        key = { it.id },
                    ) { tx ->
                        DashboardTxRow(tx = tx, onClick = { onOpenTransaction(tx) })
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(72.dp))
                }
            }
        }
    }

    if (showCustomRangeDialog) {
        CustomDateRangeDialog(
            initialFrom = state.customFrom,
            initialTo = state.customTo,
            onDismiss = { showCustomRangeDialog = false },
            onApply = { from, to ->
                showCustomRangeDialog = false
                onSetCustomRange(from, to)
            },
        )
    }
}

@Composable
private fun KpiCard(
    title: String,
    amount: String,
    accent: Color,
    container: Color,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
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
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = container,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.size(30.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { icon() }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = amount,
                style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FundSourcesCard(sources: List<FundSource>) {
    val total = sources.sumOf { it.balancePaisa }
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
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Fund Sources", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = Money.formatBDT(total),
                    style = MonoAmountStyle,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            HorizontalDivider()
            sources.forEach { src ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (src.active) src.name else "${src.name} (Inactive)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        )
                        Text(
                            text = "In ${Money.formatBDT(src.incomePaisa)} · Out ${Money.formatBDT(src.spentPaisa)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = Money.formatBDT(src.balancePaisa),
                        style = MonoAmountStyle,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeadBreakdownCard(
    title: String,
    rows: List<HeadTotal>,
    totalPaisa: Long,
    isIncome: Boolean,
) {
    val palette = if (isIncome) {
        listOf(
            Color(0xFF006C45),
            Color(0xFF158561),
            Color(0xFF3CA17B),
            Color(0xFF005BA6),
            Color(0xFF4A154B),
            Color(0xFF63BD90),
        )
    } else {
        listOf(
            Color(0xFFB42318),
            Color(0xFFD92D20),
            Color(0xFFB54708),
            Color(0xFF7D2E85),
            Color(0xFF1C73C5),
            Color(0xFFF04438),
        )
    }
    val sorted = remember(rows) { rows.sortedByDescending { it.totalPaisa } }
    val denom = totalPaisa.coerceAtLeast(1L).toFloat()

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
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Canvas(modifier = Modifier.size(84.dp)) {
                    var startAngle = -90f
                    sorted.take(6).forEachIndexed { idx, row ->
                        val sweep = (row.totalPaisa.toFloat() / denom) * 360f
                        drawArc(
                            color = palette[idx % palette.size],
                            startAngle = startAngle,
                            sweepAngle = sweep.coerceAtLeast(2f),
                            useCenter = false,
                            style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Butt),
                        )
                        startAngle += sweep
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    sorted.take(6).forEachIndexed { idx, row ->
                        val pct = ((row.totalPaisa.toFloat() / denom) * 100f).toInt()
                        val color = palette[idx % palette.size]
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(color),
                                    )
                                    Text(
                                        text = "${row.head} ($pct%)",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = Money.formatBDT(row.totalPaisa),
                                    style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (row.totalPaisa.toFloat() / denom).coerceIn(0f, 1f) },
                                color = color,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTxRow(
    tx: LedgerTransaction,
    onClick: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    val isIncome = tx.kind == "income"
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
            .clickable(onClick = onClick)
            .testTag("dashboard_tx_${tx.id}"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = if (isIncome) financeColors.incomeContainer else financeColors.expenseContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isIncome) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = if (isIncome) financeColors.income else financeColors.expense,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${tx.voucherNo} · ${tx.head}",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${DhakaTime.formatShortDate(tx.txDate)} · ${tx.counterparty}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = (if (isIncome) "+" else "-") + Money.formatBDT(tx.amountPaisa),
                style = MonoAmountStyle,
                color = if (isIncome) financeColors.income else financeColors.expense,
            )
        }
    }
}

@Composable
private fun CustomDateRangeDialog(
    initialFrom: String,
    initialTo: String,
    onDismiss: () -> Unit,
    onApply: (String, String) -> Unit,
) {
    var from by remember { mutableStateOf(initialFrom) }
    var to by remember { mutableStateOf(initialTo) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Date Range") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                    value = from,
                    onValueChange = { from = it },
                    label = { Text("From (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_from_input"),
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
                    value = to,
                    onValueChange = { to = it },
                    label = { Text("To (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_to_input"),
                )
            }
        },
        confirmButton = {
            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                onClick = { onApply(from.trim(), to.trim()) },
                modifier = Modifier.testTag("custom_range_apply"),
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
