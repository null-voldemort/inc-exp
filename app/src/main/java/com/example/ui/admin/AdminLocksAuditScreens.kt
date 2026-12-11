package com.example.ui.admin

import com.example.ui.theme.cardBorder
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.money.Money
import com.example.core.time.DhakaTime
import com.example.data.model.PeriodLock
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountStyle

@Composable
fun AdminLocksAuditSection(
    state: AdminUiState,
    isOnline: Boolean,
    viewModel: AdminViewModel,
    onOpenTransactionId: (String) -> Unit,
) {
    var lockMonth by remember { mutableStateOf(DhakaTime.currentMonth()) }
    var lockNote by remember { mutableStateOf("") }
    var unlockingTarget by remember { mutableStateOf<PeriodLock?>(null) }
    val financeColors = LocalFinanceColors.current

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Audit Chain Verification Card
        item {
            val v = state.verification
            val isBad = v != null && !v.ok
            Surface(
                color = if (isBad) MaterialTheme.colorScheme.errorContainer else financeColors.incomeContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            if (isBad) Icons.Rounded.Warning else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (isBad) MaterialTheme.colorScheme.error else financeColors.income,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    v == null -> "Audit Hash Chain"
                                    v.ok -> "Hash Chain Verified — Zero Unrecorded Edits"
                                    else -> "TAMPER ALERT: Hash Chain or State Mismatch"
                                },
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = if (v == null) {
                                    "Run cryptographic check across ${state.audit.size} loaded blocks."
                                } else {
                                    "${v.totalEntries} blocks verified · ${DhakaTime.formatStamp(v.checkedAt)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    if (v != null && v.brokenLinks.isNotEmpty()) {
                        v.brokenLinks.forEach { b ->
                            Text(
                                "Broken block #${b.seq} (${b.voucherNo}): ${b.issue}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    if (v != null && v.stateMismatches.isNotEmpty()) {
                        v.stateMismatches.forEach { m ->
                            Text(
                                "State mismatch ${m.voucherNo}: ${m.issue}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    Button(
                        enabled = isOnline && !state.busy,
                        onClick = { viewModel.verifyAuditChain() },
                        modifier = Modifier.testTag("verify_audit_chain_button"),
                    ) {
                        Text(if (state.busy) "Verifying…" else "Verify Cryptographic Chain")
                    }
                }
            }
        }

        // Lock a Month Form
        item {
            Card(border = cardBorder(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Lock Accounting Period", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = lockMonth,
                        onValueChange = { lockMonth = it },
                        label = { Text("Month Key (YYYY-MM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("lock_month_input"),
                    )
                    OutlinedTextField(
                        value = lockNote,
                        onValueChange = { lockNote = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        enabled = isOnline && !state.busy && DhakaTime.isValidMonthKey(lockMonth.trim()),
                        onClick = {
                            viewModel.lockPeriod(
                                lockMonth.trim(),
                                lockNote.trim().ifBlank { "Signed off by Finance Admin" },
                            ) { lockNote = "" }
                        },
                        modifier = Modifier.testTag("lock_period_button"),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Lock Period")
                    }
                }
            }
        }

        // Active Period Locks
        item { Text("Locked Periods (${state.locks.size})", style = MaterialTheme.typography.titleMedium) }
        if (state.locks.isEmpty()) {
            item {
                Card(border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Text("No periods are locked.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(16.dp))
                }
            }
        } else {
            items(state.locks, key = { it.periodKey }) { lock ->
                Card(border = cardBorder(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().testTag("period_lock_${lock.periodKey}"),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lock.label.ifBlank { lock.periodKey }, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Locked by ${lock.lockedByName} · ${DhakaTime.formatStamp(lock.lockedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(
                                enabled = isOnline && !state.busy && state.rateLimitSecondsRemaining == 0,
                                onClick = { unlockingTarget = lock },
                                modifier = Modifier.testTag("unlock_${lock.periodKey}"),
                            ) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Unlock")
                            }
                        }
                        Text(
                            "In ${Money.formatBDT(lock.incomePaisa)} · Out ${Money.formatBDT(lock.expensePaisa)} · Close ${Money.formatBDT(lock.closingPaisa)}",
                            style = MonoAmountStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!lock.note.isNullOrBlank()) {
                            Text(lock.note, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // Audit Trail Blocks
        item { Text("Recent Audit Chain Blocks (${state.audit.size})", style = MaterialTheme.typography.titleMedium) }
        items(state.audit.take(60), key = { "${it.seq}_${it.entryHash}" }) { block ->
            Card(border = cardBorder(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = block.entryId.isNotBlank()) { onOpenTransactionId(block.entryId) },
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("#${block.seq} · ${block.eventType} · ${block.voucherNo}", style = MaterialTheme.typography.labelLarge)
                        if (block.amountDeltaPaisa != 0L) {
                            Text(Money.formatDeltaBDT(block.amountDeltaPaisa), style = MonoAmountStyle)
                        }
                    }
                    Text(
                        "${block.actorName} (${block.actorRole}) · ${DhakaTime.formatStamp(block.at)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (block.reason.isNotBlank()) {
                        Text(block.reason, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (unlockingTarget != null) {
        val lock = unlockingTarget!!
        var reason by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var localErr by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { unlockingTarget = null },
            title = { Text("Unlock ${lock.periodKey}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Provide an audit reason and confirm your Admin password.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (min 3 chars) *") },
                        modifier = Modifier.fillMaxWidth().testTag("unlock_reason_input"),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Admin Password *") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("unlock_password_input"),
                    )
                    localErr?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(
                    enabled = !state.busy && state.rateLimitSecondsRemaining == 0,
                    onClick = {
                        if (reason.trim().length < 3) {
                            localErr = "Reason must be at least 3 characters."
                            return@Button
                        }
                        if (password.isEmpty()) {
                            localErr = "Enter your Admin password."
                            return@Button
                        }
                        localErr = null
                        viewModel.unlockPeriod(lock.periodKey, reason.trim(), password) {
                            unlockingTarget = null
                        }
                    },
                    modifier = Modifier.testTag("unlock_confirm_button"),
                ) {
                    Text("Unlock")
                }
            },
            dismissButton = { TextButton(onClick = { unlockingTarget = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminActivitySecuritySection(
    state: AdminUiState,
    onRefresh: () -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Activity (${state.activity.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Security (${state.securityEvents.size})") })
        }

        if (state.loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                OutlinedButton(onClick = onRefresh) { Text("Refresh Logs") }
            }
            if (tab == 0) {
                items(state.activity, key = { it.id }) { ev ->
                    Card(border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${ev.by} · ${ev.action}", style = MaterialTheme.typography.titleSmall)
                                ev.amountPaisa?.let { Text(Money.formatBDT(it), style = MonoAmountStyle) }
                            }
                            Text(
                                listOfNotNull(ev.voucherNo, ev.head, DhakaTime.formatStamp(ev.at)).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!ev.detail.isNullOrBlank()) {
                                Text(ev.detail, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            } else {
                items(state.securityEvents, key = { it.id }) { sec ->
                    Card(border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(sec.type, style = MaterialTheme.typography.titleSmall)
                                Text("@${sec.username}", style = MaterialTheme.typography.labelMedium)
                            }
                            Text(sec.detail, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${sec.ip} · ${DhakaTime.formatStamp(sec.at)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminBinSection(
    state: AdminUiState,
    isOnline: Boolean,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onRestore: (String) -> Unit,
    onOpenTransactionId: (String) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${state.binItems.size} Voided Entries", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = onRefresh) { Text("Refresh") }
            }
        }
        if (state.loading && state.binItems.isEmpty()) {
            item { Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else if (state.binItems.isEmpty()) {
            item {
                Card(border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Text("Voided bin is empty.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(20.dp))
                }
            }
        } else {
            items(state.binItems, key = { it.id }) { tx ->
                Card(border = cardBorder(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenTransactionId(tx.id) },
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${tx.voucherNo} · ${tx.head}", style = MaterialTheme.typography.titleSmall)
                            Text(Money.formatBDT(tx.amountPaisa), style = MonoAmountStyle.copy(fontWeight = FontWeight.SemiBold))
                        }
                        if (!tx.deleteReason.isNullOrBlank()) {
                            Text("Void reason: ${tx.deleteReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Deleted by ${tx.deletedBy.orEmpty()} · ${tx.deletedAt?.let { DhakaTime.formatStamp(it) }.orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                enabled = isOnline && !state.busy,
                                onClick = { onRestore(tx.id) },
                                modifier = Modifier.testTag("bin_restore_${tx.id}"),
                            ) {
                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Restore")
                            }
                        }
                    }
                }
            }
            if (state.binHasMore) {
                item {
                    OutlinedButton(
                        enabled = !state.busy,
                        onClick = onLoadMore,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (state.busy) "Loading…" else "Load More")
                    }
                }
            }
        }
    }
}
