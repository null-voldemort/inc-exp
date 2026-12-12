package com.example.ui.statement

import com.example.ui.theme.cardBorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.money.Money
import com.example.core.time.DhakaTime
import com.example.data.model.HeadTotal
import com.example.data.model.PeriodSummaryResponse
import java.io.OutputStream

@Composable
fun StatementScreen(
    state: StatementUiState,
    isAdmin: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRefresh: () -> Unit,
    onLock: () -> Unit,
    onUnlock: (reason: String, password: String) -> Unit,
    onApplyPreset: (String) -> Unit,
    onEditRange: (String, String) -> Unit,
    onApplyRange: (String, String) -> Unit,
    onExport: (format: String, label: String, output: OutputStream) -> Unit,
    onOpenAllRecords: (from: String, to: String) -> Unit,
    onOpenBucket: (kind: String, head: String, from: String, to: String) -> Unit,
) {
    val context = LocalContext.current
    var pendingFormat by remember { mutableStateOf("xlsx") }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var unlockReason by remember { mutableStateOf("") }
    var unlockPassword by remember { mutableStateOf("") }
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) {
            val output = context.contentResolver.openOutputStream(uri)
            if (output != null) onExport(pendingFormat, "Statement-${state.from}-to-${state.to}", output)
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) context.contentResolver.openOutputStream(uri)?.let { onExport("pdf", "Statement-${state.from}-to-${state.to}", it) }
    }
    val summary = state.summary
    val rangeLabel = summary?.label ?: state.rangeLabel
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Statement Sheet", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Period summary · category breakdown", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("today" to "Today", "yesterday" to "Yesterday", "week" to "This week", "month" to "This month", "last" to "Last month", "year" to "This year").forEach { (id, label) ->
                FilterChip(selected = false, onClick = { onApplyPreset(id) }, label = { Text(label) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),value = state.from, onValueChange = { onEditRange(it, state.to) }, label = { Text("From · YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),value = state.to, onValueChange = { onEditRange(state.from, it) }, label = { Text("To · YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (state.month.isNotBlank()) {
                IconButton(onClick = onPrevious) { Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Previous month") }
                Text(DhakaTime.formatMonthLabel(state.month), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IconButton(onClick = onNext) { Icon(Icons.Rounded.ArrowForwardIos, contentDescription = "Next month") }
            } else {
                Text(rangeLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),onClick = { onApplyRange(state.from, state.to) }) { Text("Apply") }
        }
        if (state.error != null) Text(state.error, color = MaterialTheme.colorScheme.error)
        if (state.message != null) Text(state.message, color = MaterialTheme.colorScheme.primary)
        if (state.exporting) Text("Preparing export… ${state.exportProgress} transactions loaded", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (state.loading && summary == null) {
            Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator() }
        } else if (summary != null) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("Opening balance", summary.openingBalancePaisa)
                        MetricCard("Period income", summary.periodIncomePaisa)
                        MetricCard("Total available", summary.totalAvailablePaisa)
                        MetricCard("Period expense", summary.periodExpensePaisa)
                        MetricCard("Closing balance", summary.closingBalancePaisa, emphasize = true)
                    }
                }
                item { Text("Income by category · ${summary.incomeCount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                items(summary.incomeByHead, key = { "in_${it.head}" }) { row -> BucketRow(row, true) { onOpenBucket("income", row.head, summary.from, summary.to) } }
                item { Text("Expense by category · ${summary.expenseCount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                items(summary.expenseByHead, key = { "out_${it.head}" }) { row -> BucketRow(row, false) { onOpenBucket("expense", row.head, summary.from, summary.to) } }
                item {
                    val activeLock = state.locks.firstOrNull { it.periodKey == state.month && state.month.isNotBlank() }
                    if (activeLock != null) {
                        Text("Locked by ${activeLock.lockedByName}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        if (isAdmin && state.month.isNotBlank()) {
                            OutlinedButton(onClick = { showUnlockDialog = true }, enabled = !state.unlocking, modifier = Modifier.fillMaxWidth()) {
                                Text(if (state.unlocking) "Unlocking…" else "Unlock month (admin)")
                            }
                        }
                    } else if (isAdmin && state.month.isNotBlank()) {
                        OutlinedButton(onClick = onLock, enabled = !state.locking, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Lock, contentDescription = null)
                            Text(if (state.locking) "Signing off…" else "Sign off & lock month", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    OutlinedButton(onClick = { pendingFormat = "xlsx"; createDocument.launch("Statement-${state.from}-to-${state.to}.xlsx") }, enabled = !state.exporting, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Download, contentDescription = null); Text("Download Excel statement", modifier = Modifier.padding(start = 8.dp))
                    }
                    OutlinedButton(onClick = { pdfLauncher.launch("Statement-${state.from}-to-${state.to}.pdf") }, enabled = !state.exporting, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Download, contentDescription = null); Text("Download printable PDF", modifier = Modifier.padding(start = 8.dp))
                    }
                    OutlinedButton(onClick = { pendingFormat = "csv"; createDocument.launch("Statement-${state.from}-to-${state.to}.csv") }, enabled = !state.exporting, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Download, contentDescription = null); Text("Download itemized CSV", modifier = Modifier.padding(start = 8.dp))
                    }
                    OutlinedButton(onClick = { onOpenAllRecords(summary.from, summary.to) }, modifier = Modifier.fillMaxWidth()) {
                        Text("View all ${summary.periodTransactionCount} records")
                    }
                    OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("Refresh statement") }
                }
            }
        }
    }
    if (showUnlockDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.unlocking) showUnlockDialog = false },
            title = { Text("Unlock ${state.month}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Unlocking a signed-off month is an audited administrator action.")
                    OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),value = unlockReason, onValueChange = { unlockReason = it }, label = { Text("Reason for unlocking") }, singleLine = false)
                    OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),value = unlockPassword, onValueChange = { unlockPassword = it }, label = { Text("Admin password") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                }
            },
            confirmButton = {
                TextButton(enabled = !state.unlocking && unlockReason.isNotBlank() && unlockPassword.isNotBlank(), onClick = {
                    onUnlock(unlockReason, unlockPassword)
                    showUnlockDialog = false
                    unlockPassword = ""
                }) { Text("Confirm unlock") }
            },
            dismissButton = { TextButton(onClick = { showUnlockDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun MetricCard(label: String, paisa: Long, emphasize: Boolean = false) {
    Card(
            border = cardBorder(),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),colors = CardDefaults.cardColors(containerColor = if (emphasize) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(Money.formatBDT(paisa), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BucketRow(row: HeadTotal, income: Boolean, onClick: () -> Unit) {
    Card(
            border = cardBorder(),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.head, fontWeight = FontWeight.SemiBold)
                Text("${row.count} records · Tap to view", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text((if (income) "+" else "−") + Money.formatBDT(row.totalPaisa), color = if (income) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        }
    }
}
